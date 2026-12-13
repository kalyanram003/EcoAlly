package com.backend.ecoally.support;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** A fake EcoLens /analyze endpoint with a chosen decision and delay. */
public final class MlStub {

    private static final HttpServer SERVER;
    private static volatile String decision = "AUTO_APPROVED";
    private static volatile double multiplier = 1.5;
    private static volatile long delayMs = 0;
    public static final AtomicInteger CALLS = new AtomicInteger();
    public static volatile String lastRequestBody = "";

    static {
        try {
            SERVER = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        SERVER.setExecutor(Executors.newCachedThreadPool());
        SERVER.createContext("/analyze", ex -> {
            CALLS.incrementAndGet();
            lastRequestBody = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            String body = """
                    {"success":true,"category":"plant","confidence":91.0,"ecoScore":82,
                     "detectedSpecies":"Neem Tree (Azadirachta indica)","isNativeSpecies":true,
                     "autoDecision":"%s","autoDecisionReason":"stub","bonusMultiplier":%s,
                     "scoreBreakdown":{},"cheatFlags":[]}""".formatted(decision, multiplier);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            try {
                ex.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(bytes);
                }
            } catch (IOException ignored) {
                // client gave up (timeout test)
            }
        });
        SERVER.start();
    }

    private MlStub() {}

    public static String url() {
        return "http://127.0.0.1:" + SERVER.getAddress().getPort();
    }

    public static void respond(String autoDecision, double bonusMultiplier, long delay) {
        decision = autoDecision;
        multiplier = bonusMultiplier;
        delayMs = delay;
    }
}
