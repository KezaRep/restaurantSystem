package client;

import model.Message;
import model.SettingsConfig;
import rmi.ClientCallback;
import rmi.RestaurantRemote;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * RMI transport dung chung cho cac client.
 *
 * <p>Retry ket noi khong tu dong gui lai nghiep vu. Cac nghiep vu co the ghi
 * du lieu phai tu giu requestId va chi gui lai cung requestId sau khi timeout,
 * vi vay reconnect khong the tao order/payment trung.</p>
 */
public final class NetworkClient {
    private static final int DEFAULT_TIMEOUT_MS = 5_000;
    private static final int DEFAULT_HEARTBEAT_MS = 5_000;
    private static final int MAX_BACKOFF_MS = 30_000;

    private final Object lifecycleLock = new Object();
    private final AtomicLong generation = new AtomicLong();
    private final String role;
    private final Consumer<Message> onMessage;
    private final Consumer<String> onState;

    private volatile String username = "";
    private volatile boolean connected;
    private volatile boolean manuallyClosed = true;
    private volatile int requestTimeoutMs = DEFAULT_TIMEOUT_MS;
    private volatile int heartbeatIntervalMs = DEFAULT_HEARTBEAT_MS;
    private volatile int reconnectIntervalMs = 3_000;
    private volatile boolean autoReconnect = true;
    private volatile boolean failover = true;
    private volatile String lastState = "";

    private volatile Thread supervisor;
    private volatile RemoteSession session;
    private volatile ExecutorService rpcExecutor;
    private Endpoint primary;
    private Endpoint backup;

    private record Endpoint(String host, int port) {}

    private static final class RemoteSession {
        private final RestaurantRemote remote;
        private final String clientId;
        private final ClientCallback callback;
        private final Endpoint endpoint;

        private RemoteSession(RestaurantRemote remote, String clientId,
                              ClientCallback callback, Endpoint endpoint) {
            this.remote = remote;
            this.clientId = clientId;
            this.callback = callback;
            this.endpoint = endpoint;
        }
    }

    private static final class CallbackImpl extends UnicastRemoteObject implements ClientCallback {
        private final Consumer<Message> sink;

        private CallbackImpl(Consumer<Message> sink, int port) throws RemoteException {
            super(port);
            this.sink = sink;
        }

        @Override
        public void onMessage(Message message) {
            if (message != null) sink.accept(message);
        }
    }

    public NetworkClient(String role, Consumer<Message> onMessage, Consumer<String> onState) {
        this.role = Objects.requireNonNullElse(role, "CLIENT");
        this.onMessage = Objects.requireNonNull(onMessage, "onMessage");
        this.onState = Objects.requireNonNull(onState, "onState");
    }

    public void setUsername(String username) {
        this.username = Objects.requireNonNullElse(username, "");
    }

    public void configure(SettingsConfig.Connection settings) {
        if (settings == null) return;
        requestTimeoutMs = Math.max(1_000, settings.timeoutMs());
        heartbeatIntervalMs = Math.max(1_000, Math.min(DEFAULT_HEARTBEAT_MS, requestTimeoutMs));
        reconnectIntervalMs = Math.max(500, settings.reconnectIntervalMs());
        autoReconnect = settings.autoReconnect();
        failover = settings.failover();
    }

    /** Ket noi theo host chinh va cau hinh backup qua system properties/env. */
    public void connect(String host, int port) {
        String backupHost = firstNonBlank(
                System.getProperty("restaurant.backup.host"),
                System.getenv("RESTAURANT_BACKUP_HOST"), host);
        int backupPort = intProperty("restaurant.backup.port", "RESTAURANT_BACKUP_PORT",
                port == 1099 ? 1100 : port + 1);
        connect(host, port, backupHost, backupPort);
    }

    /** Bat dau dung mot supervisor cho toan bo vong doi cua client. */
    public void connect(String primaryHost, int primaryPort, String backupHost, int backupPort) {
        Endpoint newPrimary = new Endpoint(normalizeHost(primaryHost), primaryPort);
        Endpoint newBackup = new Endpoint(normalizeHost(backupHost), backupPort);
        final long run;
        synchronized (lifecycleLock) {
            stopLocked(false);
            primary = newPrimary;
            backup = newBackup;
            manuallyClosed = false;
            connected = false;
            run = generation.incrementAndGet();
            rpcExecutor = newRpcExecutor();
            supervisor = new Thread(() -> supervise(run), "RMI-CONNECTION-" + role);
            supervisor.setDaemon(true);
            supervisor.start();
        }
        emitState("Reconnecting • dang tim server...");
    }

    private void supervise(long run) {
        int backoff = Math.max(500, reconnectIntervalMs);
        while (isCurrent(run)) {
            Endpoint[] endpoints = failover && !primary.equals(backup)
                    ? new Endpoint[]{primary, backup} : new Endpoint[]{primary};
            boolean established = false;
            for (Endpoint endpoint : endpoints) {
                if (!isCurrent(run)) return;
                try {
                    RemoteSession candidate = openSession(endpoint);
                    if (candidate == null) continue;
                    established = true;
                    backoff = Math.max(500, reconnectIntervalMs);
                    while (isCurrent(run) && isActive(candidate)) {
                        sleepInterruptibly(heartbeatIntervalMs);
                        if (!isCurrent(run) || !isActive(candidate)) break;
                        try {
                            call(() -> {
                                candidate.remote.heartbeat(candidate.clientId);
                                return null;
                            });
                            emitState("Online • " + candidate.endpoint.host + ":" + candidate.endpoint.port);
                        } catch (Exception heartbeatFailure) {
                            dropSession(candidate);
                            emitState("Offline • mat ket noi, dang Reconnecting...");
                        }
                    }
                    if (!isCurrent(run)) return;
                } catch (Exception failure) {
                    emitState("Offline • " + endpoint.host + ":" + endpoint.port + " khong kha dung");
                }
            }
            if (!isCurrent(run) || (!autoReconnect && !established)) return;
            emitState("Reconnecting • thu lai sau " + backoff + "ms...");
            sleepInterruptibly(backoff);
            backoff = Math.min(MAX_BACKOFF_MS, backoff * 2);
        }
    }

    private RemoteSession openSession(Endpoint endpoint) throws Exception {
        emitState("Connecting • " + endpoint.host + ":" + endpoint.port);
        Registry registry = call(() -> LocateRegistry.getRegistry(endpoint.host, endpoint.port));
        RestaurantRemote candidate = call(() -> (RestaurantRemote) registry.lookup("RestaurantService"));
        CallbackImpl callback = null;
        RemoteSession opened = null;
        String id = null;
        try {
            configureRmiHostname();
            callback = new CallbackImpl(onMessage, callbackPort());
            CallbackImpl callbackForRegister = callback;
            id = call(() -> candidate.register(username, role, callbackForRegister));
            opened = new RemoteSession(candidate, id, callback, endpoint);
            synchronized (lifecycleLock) {
                if (manuallyClosed) throw new RemoteException("Client da dong");
                session = opened;
                connected = true;
            }
            emitState("Online • " + endpoint.host + ":" + endpoint.port + " • " + candidate.nodeId());
            // Snapshot luon duoc yeu cau lai sau moi lan failover/reconnect.
            RemoteSession snapshotSession = opened;
            call(() -> {
                candidate.send(snapshotSession.clientId,
                        new Message(Message.Type.REQUEST_SNAPSHOT, role, 0, ""));
                return null;
            });
            return opened;
        } catch (Exception failure) {
            synchronized (lifecycleLock) {
                if (session == opened) {
                    session = null;
                    connected = false;
                }
            }
            cleanup(candidate, id, callback);
            throw failure;
        }
    }

    /** Gui mot lan, khong retry mu. Caller giu nguyen requestId de retry an toan. */
    public void send(Message message) {
        RemoteSession current = session;
        if (current == null || !connected) {
            emitState("Offline • chua ket noi");
            return;
        }
        try {
            call(() -> {
                current.remote.send(current.clientId, message);
                return null;
            });
        } catch (Exception failure) {
            dropSession(current);
            emitState("Offline • gui that bai, du lieu chua duoc tu dong gui lai");
        }
    }

    public boolean isConnected() {
        return connected;
    }

    public void close() {
        synchronized (lifecycleLock) {
            manuallyClosed = true;
            generation.incrementAndGet();
            stopLocked(true);
        }
        emitState("Offline • da dong ket noi");
    }

    private <T> T call(Callable<T> operation) throws Exception {
        ExecutorService executor = rpcExecutor;
        if (executor == null || executor.isShutdown()) throw new RemoteException("RPC executor da dong");
        Future<T> future = executor.submit(operation);
        try {
            return future.get(Math.max(1_000, requestTimeoutMs), TimeUnit.MILLISECONDS);
        } catch (TimeoutException | CancellationException timeout) {
            future.cancel(true);
            throw new RemoteException("RMI request timeout sau " + requestTimeoutMs + "ms", timeout);
        } catch (ExecutionException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof Exception exception) throw exception;
            throw new RemoteException("RMI request failed", cause);
        }
    }

    private void dropSession(RemoteSession expected) {
        synchronized (lifecycleLock) {
            if (session != expected) return;
            session = null;
            connected = false;
        }
        cleanup(expected.remote, expected.clientId, expected.callback);
    }

    private void cleanup(RestaurantRemote candidate, String id, ClientCallback callback) {
        if (candidate != null && id != null) {
            try { candidate.disconnect(id); } catch (Exception ignored) { }
        }
        if (callback != null) {
            try { UnicastRemoteObject.unexportObject(callback, true); } catch (Exception ignored) { }
        }
    }

    private void stopLocked(boolean shutdownExecutor) {
        Thread oldSupervisor = supervisor;
        supervisor = null;
        RemoteSession oldSession = session;
        session = null;
        connected = false;
        if (oldSession != null) cleanup(oldSession.remote, oldSession.clientId, oldSession.callback);
        if (oldSupervisor != null) oldSupervisor.interrupt();
        if (rpcExecutor != null) {
            rpcExecutor.shutdownNow();
            rpcExecutor = null;
        }
    }

    private boolean isActive(RemoteSession candidate) {
        return connected && session == candidate;
    }

    private boolean isCurrent(long run) {
        return !manuallyClosed && generation.get() == run;
    }

    private void sleepInterruptibly(int millis) {
        try { Thread.sleep(Math.max(1, millis)); }
        catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }

    private void emitState(String state) {
        if (state.equals(lastState)) return;
        lastState = state;
        try { onState.accept(state); } catch (RuntimeException ignored) { }
    }

    private static ExecutorService newRpcExecutor() {
        return Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "RMI-RPC");
            thread.setDaemon(true);
            return thread;
        });
    }

    private static String normalizeHost(String host) {
        return firstNonBlank(host, "127.0.0.1");
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) if (value != null && !value.isBlank()) return value.trim();
        return "127.0.0.1";
    }

    private static int intProperty(String property, String env, int fallback) {
        String value = firstNonBlank(System.getProperty(property), System.getenv(env), String.valueOf(fallback));
        try { return Integer.parseInt(value); } catch (NumberFormatException ignored) { return fallback; }
    }

    private static int callbackPort() {
        return Math.max(0, intProperty("restaurant.rmi.callbackPort", "RMI_CALLBACK_PORT", 0));
    }

    private static void configureRmiHostname() {
        String hostname = System.getProperty("restaurant.rmi.hostname");
        if (hostname == null || hostname.isBlank()) hostname = System.getenv("RMI_HOSTNAME");
        if (hostname != null && !hostname.isBlank()) System.setProperty("java.rmi.server.hostname", hostname.trim());
    }
}
