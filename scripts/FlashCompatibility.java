// Standalone compatibility check for the two Qetara Flash protocol libraries.
// Each side has its own class loader. Use trusted local JARs and an unused output
// directory. Only synthetic files, an ephemeral loopback port and no UDP.
import java.io.File;
import java.io.IOException;
import java.lang.reflect.*;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

public final class FlashCompatibility {
    static final String PREFIX = "com.example.wifidrop.protocol.flash.";
    static final String LOCAL = "127.0.0.1";
    static final String MESSAGE = "  Pregunta \u00bfqu\u00e9 tal? \ud83d\udc4b\r\nCafe\u0301\t\n\u7b2c\u4e8c\u884c\n  ";
    static final String AT_LIMIT = "\ud83d\udc4b".repeat(4096);

    static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    static Object get(Object object, String property) throws Exception {
        return object.getClass().getMethod("get" + property).invoke(object);
    }
    static List<?> list(Object object, String property) throws Exception {
        return (List<?>) get(object, property);
    }
    static String sha(Path path) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
    }

    static final class Device implements AutoCloseable, InvocationHandler {
        final URLClassLoader loader;
        final String label;
        final Path root;
        final Path inbox;
        final Object engine;
        final Object text;
        final Object local;
        final BlockingQueue<Object> approvals = new LinkedBlockingQueue<>();
        final List<String> errors = new CopyOnWriteArrayList<>();
        final List<File> received = new CopyOnWriteArrayList<>();
        final List<Object> completed = new CopyOnWriteArrayList<>();

        Class<?> type(String name) throws ClassNotFoundException {
            return loader.loadClass(PREFIX + name);
        }
        Device(String label, Path jar, Path root) throws Exception {
            this.label = label;
            this.root = Files.createDirectory(root);
            inbox = this.root.resolve("inbox");
            loader = new URLClassLoader(new URL[]{jar.toUri().toURL()}, FlashCompatibility.class.getClassLoader());
            require(type("FlashEngine").getClassLoader() == loader, "Remove protocol jars from the parent classpath");
            var spec = type("FlashConfig");
            // Options after bindAddress vary by version. Match known signatures and keep discovery off.
            Class<?>[] signature = {int.class, int.class, long.class, long.class, int.class, int.class,
                long.class, int.class, boolean.class, String.class, loader.loadClass("kotlin.jvm.functions.Function0"),
                boolean.class, Integer.class};
            var constructor = Arrays.stream(spec.getConstructors())
                .filter(c -> switch (c.getParameterCount()) {
                    case 10, 12, 13 -> Arrays.equals(c.getParameterTypes(), Arrays.copyOf(signature, c.getParameterCount()));
                    default -> false;
                })
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Unsupported FlashConfig in " + label));
            var options = new Object[]{0, 8989, 60000L, 10000L, 4000, 5000, 1048576L, 1, false, LOCAL, null, false, null};
            var config = constructor.newInstance(Arrays.copyOf(options, constructor.getParameterCount()));
            require(LOCAL.equals(get(config, "BindAddress")) && Boolean.FALSE.equals(get(config, "DiscoveryEnabled")), "Loopback only");
            var listener = type("FlashListener");
            var proxy = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[]{listener}, this);
            engine = type("FlashEngine").getConstructor(String.class, File.class, listener, spec)
                .newInstance(label, inbox.toFile(), proxy, config);
            text = type("FlashText").getField("INSTANCE").get(null);
            local = type("FlashEngine").getMethod("start").invoke(engine);
        }
        @Override public Object invoke(Object source, Method m, Object[] args) throws Exception {
            switch (m.getName()) {
                case "onApproval" -> approvals.offer(args[0]);
                case "onReceived" -> received.add((File)get(args[0], "File"));
                case "onCompleted" -> completed.add(args[0]);
                case "onError" -> errors.add((String)get(args[0], "Code"));
                case "toString" -> { return label; }
                case "hashCode" -> { return System.identityHashCode(source); }
                case "equals" -> { return source == args[0]; }
            }
            return null;
        }
        Object snapshot() throws Exception {
            return type("FlashEngine").getMethod("snapshot").invoke(engine);
        }
        Object find(Device target) throws Exception {
            var port = (Integer)get(target.local, "Port");
            var id = get(target.local, "LocalId");
            type("FlashEngine").getMethod("discoverAt",String.class,int.class).invoke(engine,LOCAL,port);
            long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
            while (System.nanoTime() < limit && errors.isEmpty()) {
                for (Object peer : list(snapshot(),"Peers")) {
                    if (id.equals(get(peer,"Id")) && LOCAL.equals(get(peer,"Address"))
                            && port.equals(get(peer,"Port")) && target.label.equals(get(peer,"Label"))) return peer;
                }
                Thread.sleep(10);
            }
            throw new AssertionError("IP search failed " + label + " " + errors);
        }
        File write(String message) throws Exception {
            return (File)type("FlashText").getMethod("createFile",File.class,String.class).invoke(text,root.toFile(),message);
        }
        void answer(Object approval, boolean accepted) throws Exception {
            Object ok = type("FlashEngine").getMethod("approve",String.class,boolean.class)
                .invoke(engine,get(approval,"RequestId"),accepted);
            require(Boolean.TRUE.equals(ok), "Decision was not accepted");
        }
        int count() throws IOException {
            if (!Files.exists(inbox)) return 0;
            try (var paths = Files.walk(inbox)) { return (int) paths.filter(Files::isRegularFile).count(); }
        }
        @Override public void close() throws Exception {
            try { type("FlashEngine").getMethod("stop").invoke(engine); }
            finally { loader.close(); }
        }
    }

    static void exchange(Device sender, Device receiver, String mode) throws Exception {
        var target = sender.find(receiver);
        List<File> files = new ArrayList<>();
        boolean refusal = mode.equals("reject");
        String message = mode.equals("limit") ? AT_LIMIT : MESSAGE;
        if (mode.equals("batch")) {
            for (int n : new int[]{0, 65553}) {
                var folder = Files.createDirectory(sender.root.resolve("size-" + n));
                var bytes = new byte[n];
                new Random(20261216).nextBytes(bytes);
                files.add(Files.write(folder.resolve("same.bin"),bytes,StandardOpenOption.CREATE_NEW).toFile());
            }
        } else {
            files.add(sender.write(message));
        }
        sender.type("FlashEngine").getMethod("sendBatch",List.class,sender.type("FlashPeer"))
            .invoke(sender.engine,files,target);
        var a = sender.approvals.poll(6, TimeUnit.SECONDS);
        var b = receiver.approvals.poll(6, TimeUnit.SECONDS);
        require(a != null && b != null, "Missing prompt " + sender.errors + receiver.errors);
        String code = (String)get(a,"VerificationCode");
        require(code.length() == 19 && code.equals(get(b,"VerificationCode")), "Codes differ");
        require(list(a,"Files").size() == files.size() && list(b,"Files").size() == files.size(), "Offer count");
        for (var decision : List.of(a,b)) {
            for (int i = 0; i < files.size(); i++) {
                Object offered = list(decision,"Files").get(i);
                require(files.get(i).getName().equals(get(offered,"FileName"))
                    && Long.valueOf(files.get(i).length()).equals(get(offered,"TotalBytes")), "Unexpected offer");
            }
        }
        sender.answer(a,true);
        require(receiver.count() == 0 && receiver.received.isEmpty(), "Early delivery");
        receiver.answer(b,!refusal);
        long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < limit) {
            boolean terminal = (!sender.errors.isEmpty() || sender.completed.size() == files.size())
                && (!receiver.errors.isEmpty() || receiver.completed.size() == files.size());
            if (terminal && list(sender.snapshot(),"Operations").isEmpty() && list(receiver.snapshot(),"Operations").isEmpty()) break;
            Thread.sleep(10);
        }
        require(list(sender.snapshot(),"Operations").isEmpty() && list(receiver.snapshot(),"Operations").isEmpty(), "Pending operation");
        require(sender.approvals.isEmpty() && receiver.approvals.isEmpty() && sender.received.isEmpty(), "Unexpected repeated request");
        String result = sender.label + " -> " + receiver.label + " " + mode;
        require(refusal || sender.errors.isEmpty() && receiver.errors.isEmpty(), result + " errors " + sender.errors + receiver.errors);
        if (refusal) {
            require(sender.errors.equals(List.of("rejected")) && receiver.errors.equals(List.of("rejected")),
                result + " rejection status " + sender.errors + receiver.errors);
            require(receiver.count() == 0 && receiver.received.isEmpty() && receiver.completed.isEmpty() && sender.completed.isEmpty(),
                "Rejected content was delivered");
        } else {
            require(sender.completed.size() == files.size() && receiver.completed.size() == files.size()
                && receiver.received.size() == files.size() && receiver.count() == files.size(), "Missing receipt or duplicate");
            for (int i = 0; i < files.size(); i++) {
                File saved = receiver.received.get(i);
                require(saved.toPath().getParent().equals(receiver.inbox) && sha(saved.toPath()).equals(sha(files.get(i).toPath())),
                    result + " wrong content");
                if (!mode.equals("batch")) {
                    Object value = receiver.type("FlashText").getMethod("readReceived", File.class).invoke(receiver.text,saved);
                    require(message.equals(value), "Exact text differs");
                }
                result += " " + sha(saved.toPath());
            }
        }
        System.out.println("PASS " + result);
    }
    public static void main(String[] args) throws Exception {
        if (args.length < 3 || args.length > 4)
            throw new IllegalArgumentException("Expected baseline.jar candidate.jar newOutputFolder [rounds]");
        int rounds = args.length == 3 ? 1 : Integer.parseInt(args[3]);
        require(rounds > 0, "At least one round required");
        require(AT_LIMIT.getBytes(java.nio.charset.StandardCharsets.UTF_8).length == 16384, "Message length");
        Path[] libs = { Path.of(args[0]).toRealPath(), Path.of(args[1]).toRealPath() };
        require(!sha(libs[0]).equals(sha(libs[1])), "Different versions required");
        Path output = Files.createDirectory(Path.of(args[2]).toAbsolutePath().normalize());
        System.out.println("Baseline " + sha(libs[0]) + "\nCandidate " + sha(libs[1]));
        String[] names = {"published","preview"};
        for (int r = 0; r < rounds; r++) {
            Path round = Files.createDirectory(output.resolve("round-" + (r+1)));
            System.out.println("Round " + (r+1));
            for (int i = 0; i < 2; i++) {
                for (String mode : List.of("text", "limit", "batch", "reject")) {
                    Path test = Files.createDirectory(round.resolve(names[i] + "-" + mode));
                    try (var a = new Device(names[i], libs[i], test.resolve("sender"));
                         var b = new Device(names[1-i], libs[1-i], test.resolve("receiver"))) {
                        require(a.engine.getClass() != b.engine.getClass(), "Shared engine class");
                        exchange(a, b, mode);
                    }
                }
            }
        }
    }
}
