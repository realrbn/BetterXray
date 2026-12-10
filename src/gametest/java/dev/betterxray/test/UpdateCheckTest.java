package dev.betterxray.test;

import dev.betterxray.compat.Mc;
import com.sun.net.httpserver.HttpServer;
import dev.betterxray.update.UpdateChecker;
import dev.betterxray.update.UpdateChecker.Status;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

import dev.betterxray.gui.XRayConfigScreen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Update checker: pure JSON/version evaluation for every edge case, then the real flow against a
 * local HTTP server: no request before a world, one request in the first singleplayer world,
 * clickable local chat hint, no second request in the same session, unreachable server, HTTP
 * errors and an installed build newer than the listed one (no hint). Then the global menu message:
 * pure parsing (emoji included), and a local file source shown in the Better X-Ray menu (never in the chat).
 */
public final class UpdateCheckTest implements FabricClientGameTest {
    private static final String PAGE = "https://www.curseforge.com/minecraft/mc-mods/better-xray";
    private static final String TEXT = "[Better X-Ray: New Version is available. Update on Curseforge]";
    private static final String CHANGELOG = "Cave-Find works underground";

    @Override public void runTest(ClientGameTestContext context) {
        if (TestCompat.skip(this)) return;
        if (System.getProperty("betterxray.test.persistence") != null) return;
        checkEvaluation();
        checkChangelog();
        checkVersions();
        checkMessage();
        try {
            runServerFlow(context);
            runMenuMessage(context);
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            System.setProperty(UpdateChecker.URL_PROPERTY, "off");
            context.runOnClient(client -> UpdateChecker.resetForTests());
        }
    }

    private static String json(String latest, String url) { return json(latest, url, null); }

    /** {@code changelog}: plain text without quotes or backslashes, or null for no changelog field. */
    private static String json(String latest, String url, String changelog) {
        String entry = "{\"latest\": \"" + latest + "\"" + (url == null ? "" : ", \"url\": \"" + url + "\"")
            + (changelog == null ? "" : ", \"changelog\": \"" + changelog + "\"") + "}";
        return "{\"schema\": 1, \"mods\": {"
            + "\"1699797\": {\"fabric\": {\"26.3\": {\"latest\": \"9.9.9\", \"url\": \"https://example.com/other\"}}},"
            + "\"1713176\": {\"fabric\": {\"1.20.1\": " + entry + ", \"1.21.1\": " + entry + ", \"1.21.11\": " + entry + ", \"26.2\": " + entry + ", \"26.3\": " + entry + ", \"26.4\": " + entry + "},"
            + " \"forge\": {\"1.19.2\": {\"latest\": \"2.0.0\", \"url\": \"" + PAGE + "\"}}}}}";
    }

    private static void expect(UpdateChecker.Result result, Status status, String what) {
        if (result.status() != status) throw new AssertionError(what + ": expected " + status + " but got " + result);
    }

    private static void checkEvaluation() {
        String placeholder = json("2.0.0", PAGE);
        var update = UpdateChecker.evaluate(placeholder, "1713176", "fabric", "26.3", "1.0.10");
        expect(update, Status.UPDATE_AVAILABLE, "newer listed version");
        if (!update.latest().equals("2.0.0") || !update.url().equals(PAGE)) throw new AssertionError("Wrong entry used: " + update);
        expect(UpdateChecker.evaluate(placeholder, "1713176", "fabric", "26.2", "1.0.10"), Status.UPDATE_AVAILABLE, "26.2 entry");
        expect(UpdateChecker.evaluate(placeholder, "1713176", "fabric", "26.3-rc.1", "1.0.10"), Status.UPDATE_AVAILABLE, "release candidate falls back to its release");
        expect(UpdateChecker.evaluate(placeholder, "1713176", "fabric", "26.3", "2.0.0"), Status.UP_TO_DATE, "same version");
        expect(UpdateChecker.evaluate(placeholder, "1713176", "fabric", "26.3", "2.0"), Status.UP_TO_DATE, "2.0 == 2.0.0");
        expect(UpdateChecker.evaluate(placeholder, "1713176", "fabric", "26.3", "2.1.0"), Status.INSTALLED_NEWER, "local build newer");
        expect(UpdateChecker.evaluate(placeholder, "9999999", "fabric", "26.3", "1.0.10"), Status.PROJECT_NOT_LISTED, "unknown project");
        expect(UpdateChecker.evaluate(placeholder, "1713176", "quilt", "26.3", "1.0.10"), Status.LOADER_NOT_LISTED, "unknown loader");
        expect(UpdateChecker.evaluate(placeholder, "1713176", "fabric", "27.1", "1.0.10"), Status.MINECRAFT_NOT_LISTED, "unknown Minecraft");
        expect(UpdateChecker.evaluate(placeholder, "1713176", "fabric", "1.19.2", "1.0.10"), Status.MINECRAFT_NOT_LISTED, "Forge-only version");
        expect(UpdateChecker.evaluate(placeholder, "1713176", "fabric", "26.3.1", "1.0.10"), Status.UPDATE_AVAILABLE, "patch falls back to 26.3");
        expect(UpdateChecker.evaluate("{", "1713176", "fabric", "26.3", "1.0.10"), Status.INVALID_DATA, "truncated JSON");
        expect(UpdateChecker.evaluate("<html>404</html>", "1713176", "fabric", "26.3", "1.0.10"), Status.INVALID_DATA, "HTML page");
        expect(UpdateChecker.evaluate("[]", "1713176", "fabric", "26.3", "1.0.10"), Status.INVALID_DATA, "array root");
        expect(UpdateChecker.evaluate("{\"schema\": 1}", "1713176", "fabric", "26.3", "1.0.10"), Status.INVALID_DATA, "no mods");
        expect(UpdateChecker.evaluate("{\"mods\": {\"1713176\": {\"fabric\": {\"26.3\": {\"url\": \"" + PAGE + "\"}}}}}",
            "1713176", "fabric", "26.3", "1.0.10"), Status.INVALID_DATA, "missing latest");
        expect(UpdateChecker.evaluate(json("soon", PAGE), "1713176", "fabric", "26.3", "1.0.10"), Status.INVALID_DATA, "non-version latest");
        expect(UpdateChecker.evaluate(json("2.0.0", PAGE), "1713176", "fabric", "26.3", "dev"), Status.INVALID_DATA, "non-version installed");
        if (!UpdateChecker.evaluate(json("2.0.0", null), "1713176", "fabric", "26.3", "1.0.10").url().equals(PAGE))
            throw new AssertionError("Missing url must fall back to the CurseForge page");
        if (!UpdateChecker.evaluate(json("2.0.0", "javascript:alert(1)"), "1713176", "fabric", "26.3", "1.0.10").url().equals(PAGE))
            throw new AssertionError("Non-web url must fall back to the CurseForge page");
    }

    /** Optional per-entry changelog: shown as its own line, plain text only, absent when empty. */
    private static void checkChangelog() {
        if (UpdateChecker.evaluate(json("2.0.0", PAGE), "1713176", "fabric", "26.3", "1.0.10").changelog() != null)
            throw new AssertionError("Changelog without a changelog field");
        String[][] cases = {
            {"  Cave-Find fixed underground  ", "Cave-Find fixed underground"},
            {"", null}, {"   ", null},
            // Formatting codes are dropped, line breaks become spaces.
            {"§c§lRed\n  second line", "Red second line"},
        };
        for (String[] c : cases) {
            String text = c[0];
            var result = UpdateChecker.evaluate(withChangelog(new com.google.gson.JsonPrimitive(text)),
                "1713176", "fabric", "26.3", "1.0.10");
            expect(result, Status.UPDATE_AVAILABLE, "entry with changelog");
            if (!java.util.Objects.equals(result.changelog(), c[1]))
                throw new AssertionError("Changelog " + text + ": expected " + c[1] + " but got " + result.changelog());
            Component line = UpdateChecker.changelogMessage(result);
            if (c[1] == null ? line != null : line == null || !line.getString().equals("Changelog: " + c[1]))
                throw new AssertionError("Wrong changelog line for " + text + ": " + line);
        }
        String longText = "x".repeat(400);
        String cut = UpdateChecker.evaluate(withChangelog(new com.google.gson.JsonPrimitive(longText)),
            "1713176", "fabric", "26.3", "1.0.10").changelog();
        if (cut == null || cut.length() > 300 || !cut.endsWith("…")) throw new AssertionError("Long changelog not cut off: " + cut);
        if (UpdateChecker.evaluate(withChangelog(new com.google.gson.JsonPrimitive(5)), "1713176", "fabric", "26.3", "1.0.10").changelog() != null)
            throw new AssertionError("Non-text changelog must be ignored");
    }

    /** update-check.json with one fabric 26.3 entry (2.0.0) whose changelog is {@code changelog}. */
    private static String withChangelog(com.google.gson.JsonElement changelog) {
        var entry = new com.google.gson.JsonObject();
        entry.addProperty("latest", "2.0.0");
        entry.addProperty("url", PAGE);
        entry.add("changelog", changelog);
        var versions = new com.google.gson.JsonObject();
        versions.add("26.3", entry);
        var loaders = new com.google.gson.JsonObject();
        loaders.add("fabric", versions);
        var mods = new com.google.gson.JsonObject();
        mods.add("1713176", loaders);
        var root = new com.google.gson.JsonObject();
        root.addProperty("schema", 1);
        root.add("mods", mods);
        return root.toString();
    }

    /** With emoji inside and outside the BMP, a variation selector and a ZWJ sequence. */
    private static final String MESSAGE = "Better X-Ray for 26.4 is out now! \uD83E\uDE74 \uD83C\uDF89 \u26CF\uFE0F \uD83D\uDC68\u200D\uD83D\uDCBB \u2764";
    /** {@link #MESSAGE} as shown: variation selector and zero-width joiner removed. */
    private static final String SHOWN = "Better X-Ray for 26.4 is out now! \uD83E\uDE74 \uD83C\uDF89 \u26CF \uD83D\uDC68\uD83D\uDCBB \u2764";

    /** update-check.json whose Better X-Ray project has the given message and showMessage values (null: absent). */
    private static String withMessage(com.google.gson.JsonElement message, com.google.gson.JsonElement show) {
        var root = com.google.gson.JsonParser.parseString(json("2.0.0", PAGE)).getAsJsonObject();
        var project = root.getAsJsonObject("mods").getAsJsonObject("1713176");
        if (message != null) project.add("message", message);
        if (show != null) project.add("showMessage", show);
        return root.toString();
    }

    private static void expectMessage(String json, String expected, String what) {
        String actual = UpdateChecker.message(json, "1713176");
        if (!java.util.Objects.equals(actual, expected)) throw new AssertionError(what + ": expected " + expected + " but got " + actual);
    }

    private static void checkMessage() {
        var text = new com.google.gson.JsonPrimitive(MESSAGE);
        var yes = new com.google.gson.JsonPrimitive(true);
        expectMessage(withMessage(text, yes), SHOWN, "message shown");
        expectMessage(withMessage(text, new com.google.gson.JsonPrimitive(false)), null, "showMessage false");
        expectMessage(withMessage(text, null), null, "showMessage missing");
        expectMessage(withMessage(text, new com.google.gson.JsonPrimitive("true")), null, "showMessage as text");
        expectMessage(withMessage(null, yes), null, "message missing");
        expectMessage(withMessage(new com.google.gson.JsonPrimitive("   "), yes), null, "blank message");
        expectMessage(withMessage(new com.google.gson.JsonPrimitive(5), yes), null, "non-text message");
        expectMessage(withMessage(new com.google.gson.JsonPrimitive("\u00a7cRed\n  line\tend"), yes), "Red line end", "formatting codes and line breaks");
        String cut = UpdateChecker.message(withMessage(new com.google.gson.JsonPrimitive("y".repeat(400)), yes), "1713176");
        if (cut == null || cut.length() > 300 || !cut.endsWith("\u2026")) throw new AssertionError("Long message not cut off: " + cut);
        expectMessage("{\"mods\": {\"1699797\": {\"message\": \"other\", \"showMessage\": true}}}", null, "other project only");
        expectMessage("{\"mods\": ", null, "broken JSON");
        expectMessage("[]", null, "array root");
        // Emoji (also outside the BMP) survive the cleaning, a formatting code never leaves half of one
        // behind, lone surrogates are dropped and the cut-off counts code points.
        expectMessage(withMessage(new com.google.gson.JsonPrimitive("Out now \uD83E\uDE74\uD83C\uDF89"), yes), "Out now \uD83E\uDE74\uD83C\uDF89", "emoji");
        expectMessage(withMessage(new com.google.gson.JsonPrimitive("\u00a7\uD83E\uDE74x"), yes), "x", "formatting code before an emoji");
        expectMessage(withMessage(new com.google.gson.JsonPrimitive("a\uD83Eb"), yes), "ab", "lone surrogate");
        // Helpers Minecraft's font would draw as boxes: variation selector, ZWJ, skin tone, flag tags.
        expectMessage(withMessage(new com.google.gson.JsonPrimitive("\uD83D\uDC4D\uD83C\uDFFD \u26CF\uFE0F \uD83D\uDC68\u200D\uD83D\uDCBB \uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC7F"), yes),
            "\uD83D\uDC4D \u26CF \uD83D\uDC68\uD83D\uDCBB \uD83C\uDFF4", "emoji helpers removed");
        expectMessage("{\"mods\": {\"1713176\": {\"message\": \"\\uD83E\\uDE74 escaped\", \"showMessage\": true}}}", "\uD83E\uDE74 escaped", "JSON escape of an emoji");
        String emojiCut = UpdateChecker.message(withMessage(new com.google.gson.JsonPrimitive("\uD83E\uDE74".repeat(400)), yes), "1713176");
        if (emojiCut == null || emojiCut.codePointCount(0, emojiCut.length()) != 300 || !emojiCut.endsWith("\u2026")
            || emojiCut.codePoints().anyMatch(cp -> Character.getType(cp) == Character.SURROGATE))
            throw new AssertionError("Emoji message cut off wrongly: " + emojiCut);
        // The message does not depend on the version entries.
        String json = withMessage(text, yes);
        expect(UpdateChecker.evaluate(json, "1713176", "fabric", "26.3", "2.0.0"), Status.UP_TO_DATE, "versions with a message");
        expectMessage("{\"mods\": {\"1713176\": {\"message\": \"Plain\", \"showMessage\": true}}}", "Plain", "project without versions");
    }

    /**
     * Local file source: the menu reads it on the title screen (no network involved), shows the
     * message under the title, never in the chat, picks up edits when reopened and hides it with
     * showMessage false or the Update Check switched off.
     */
    private void runMenuMessage(ClientGameTestContext context) throws IOException {
        Path file = Files.createTempFile("betterxray-update-check", ".json");
        try {
            Files.writeString(file, withMessage(new com.google.gson.JsonPrimitive(MESSAGE), new com.google.gson.JsonPrimitive(true)));
            System.setProperty(UpdateChecker.URL_PROPERTY, file.toString());
            context.runOnClient(client -> {
                UpdateChecker.resetForTests();
                Mc.setScreen(client, new XRayConfigScreen(null));
            });
            context.waitFor(client -> UpdateChecker.menuMessage() != null, 200);
            context.waitTicks(5);
            context.runOnClient(client -> {
                if (!SHOWN.equals(UpdateChecker.menuMessage())) throw new AssertionError("Wrong menu message: " + UpdateChecker.menuMessage());
                if (UpdateChecker.lastMessage() != null || chatContains(client, SHOWN)) throw new AssertionError("Menu message reached the chat");
            });
            context.takeScreenshot("update-02-menu-message");
            // Edited file: read again when the menu is opened again.
            Files.writeString(file, withMessage(new com.google.gson.JsonPrimitive("Second message"), new com.google.gson.JsonPrimitive(true)));
            context.runOnClient(client -> Mc.setScreen(client, new XRayConfigScreen(null)));
            context.waitTicks(2);
            context.runOnClient(client -> {
                if (!"Second message".equals(UpdateChecker.menuMessage())) throw new AssertionError("Edited local file not reread: " + UpdateChecker.menuMessage());
            });
            Files.writeString(file, withMessage(new com.google.gson.JsonPrimitive(MESSAGE), new com.google.gson.JsonPrimitive(false)));
            context.runOnClient(client -> Mc.setScreen(client, new XRayConfigScreen(null)));
            context.waitTicks(2);
            context.runOnClient(client -> {
                if (UpdateChecker.menuMessage() != null) throw new AssertionError("showMessage false still shown");
            });
            Files.writeString(file, withMessage(new com.google.gson.JsonPrimitive(MESSAGE), new com.google.gson.JsonPrimitive(true)));
            context.runOnClient(client -> {
                Mc.setScreen(client, new XRayConfigScreen(null));
                var config = dev.betterxray.config.XRayConfigManager.get();
                config.updateCheckEnabled = false;
                try {
                    if (UpdateChecker.menuMessage() != null) throw new AssertionError("Message shown with the Update Check off");
                } finally {
                    config.updateCheckEnabled = true;
                    Mc.setScreen(client, null);
                }
            });
            // Web source on the title screen: opening the menu must not start a request.
            System.setProperty(UpdateChecker.URL_PROPERTY, "http://127.0.0.1:9/update-check.json");
            context.runOnClient(client -> {
                UpdateChecker.resetForTests();
                Mc.setScreen(client, new XRayConfigScreen(null));
            });
            context.waitTicks(20);
            context.runOnClient(client -> {
                if (UpdateChecker.result() != null) throw new AssertionError("Menu on the title screen started a web request");
                Mc.setScreen(client, null);
            });
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void checkVersions() {
        String[][] ordered = {{"1.0.9", "1.0.10"}, {"1.0.10", "2.0.0"}, {"2.0.0-beta.1", "2.0.0"}, {"2.0.0-beta.1", "2.0.0-beta.2"},
            {"2.0.0-alpha", "2.0.0-beta"}, {"2.0.0-beta.2", "2.0.0-beta.10"}, {"1.9", "1.10"}};
        for (String[] pair : ordered)
            if (UpdateChecker.compareVersions(pair[0], pair[1]) >= 0 || UpdateChecker.compareVersions(pair[1], pair[0]) <= 0)
                throw new AssertionError("Version order wrong: " + pair[0] + " < " + pair[1]);
        for (String[] pair : new String[][]{{"2.0", "2.0.0"}, {"v1.0.9", "1.0.9"}, {"1.0.9+build.7", "1.0.9"}})
            if (UpdateChecker.compareVersions(pair[0], pair[1]) != 0) throw new AssertionError("Versions should be equal: " + pair[0] + " " + pair[1]);
    }

    private void runServerFlow(ClientGameTestContext context) throws IOException {
        AtomicInteger requests = new AtomicInteger();
        AtomicReference<String> body = new AtomicReference<>(json("99.0.0", PAGE, CHANGELOG));
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/update-check.json", exchange -> {
            requests.incrementAndGet();
            byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            // 1. Title screen: no request yet. First singleplayer world: one request, clickable hint.
            System.setProperty(UpdateChecker.URL_PROPERTY, base + "/update-check.json");
            context.runOnClient(client -> UpdateChecker.resetForTests());
            context.waitTicks(20);
            if (requests.get() != 0 || UpdateChecker.result() != null) throw new AssertionError("Update check ran without a world");
            try (var world = TestCompat.worldBuilder(context).create()) {
                context.waitFor(client -> UpdateChecker.result() != null, 400);
                context.waitTicks(2);
                context.runOnClient(client -> {
                    expect(UpdateChecker.result(), Status.UPDATE_AVAILABLE, "local server");
                    Component message = UpdateChecker.lastMessage();
                    if (message == null || !message.getString().equals(TEXT)) throw new AssertionError("Wrong chat hint: " + message);
                    Component link = message.getSiblings().get(0);
                    if (!link.getString().equals("Update on Curseforge")
                        || !(link.getStyle().getClickEvent() instanceof ClickEvent.OpenUrl open) || !open.uri().toString().equals(PAGE))
                        throw new AssertionError("'Update on Curseforge' is not a link to " + PAGE);
                    if (message.getStyle().getClickEvent() != null) throw new AssertionError("Only the link part may be clickable");
                    if (!client.hasSingleplayerServer()) throw new AssertionError("Hint shown outside singleplayer");
                });
                context.runOnClient(client -> {
                    // The hint must really be in the local chat history (client-side system message).
                    if (!chatContains(client, TEXT)) throw new AssertionError("Hint missing from the local chat");
                    Component changelog = UpdateChecker.lastChangelog();
                    if (changelog == null || !changelog.getString().equals("Changelog: " + CHANGELOG))
                        throw new AssertionError("Wrong changelog line: " + changelog);
                    if (!chatContains(client, "Changelog: " + CHANGELOG)) throw new AssertionError("Changelog missing from the local chat");
                    TestCompat.openChat(client);
                });
                context.waitTicks(5);
                context.takeScreenshot("update-01-chat-hint");
                context.runOnClient(client -> Mc.setScreen(client, null));
                if (requests.get() != 1) throw new AssertionError("Expected exactly one request, got " + requests.get());
            }
            // 2. Second world in the same session: no new request, no new hint.
            try (var world = TestCompat.worldBuilder(context).create()) {
                context.waitTicks(40);
                if (requests.get() != 1) throw new AssertionError("Update check repeated in the same session");
            }
            // 3. Installed build newer than the listed one: checked, but no hint.
            body.set(json("0.0.1", PAGE));
            expectNoHint(context, Status.INSTALLED_NEWER);
            // 4. Project ID, Minecraft version missing; broken JSON; HTTP 404; server offline.
            body.set("{\"schema\": 1, \"mods\": {\"1699797\": {\"fabric\": {}}}}");
            expectNoHint(context, Status.PROJECT_NOT_LISTED);
            body.set("{\"schema\": 1, \"mods\": {\"1713176\": {\"fabric\": {\"1.0\": {\"latest\": \"99.0.0\"}}}}}");
            expectNoHint(context, Status.MINECRAFT_NOT_LISTED);
            body.set("{\"mods\": ");
            expectNoHint(context, Status.INVALID_DATA);
            System.setProperty(UpdateChecker.URL_PROPERTY, base + "/missing.json");
            expectNoHint(context, Status.UNREACHABLE);
        } finally {
            server.stop(0);
        }
        System.setProperty(UpdateChecker.URL_PROPERTY, base + "/update-check.json");
        expectNoHint(context, Status.UNREACHABLE);
        System.out.println("[BetterXray Update] all update-check cases passed (installed "
            + FabricLoader.getInstance().getModContainer("betterxray").orElseThrow().getMetadata().getVersion().getFriendlyString() + ")");
    }

    private static boolean chatContains(net.minecraft.client.Minecraft client, String text) {
        return TestCompat.chatContains(client, text);
    }

    private static void expectNoHint(ClientGameTestContext context, Status status) {
        context.runOnClient(client -> UpdateChecker.resetForTests());
        try (var world = TestCompat.worldBuilder(context).create()) {
            context.waitFor(client -> UpdateChecker.result() != null, 600);
            context.waitTicks(2);
            context.runOnClient(client -> {
                expect(UpdateChecker.result(), status, "server flow");
                if (UpdateChecker.lastMessage() != null || UpdateChecker.lastChangelog() != null)
                    throw new AssertionError("Hint shown for " + status);
            });
        }
    }
}
