/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fishyumc.teamadvisor.analysis.TypeChart;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Keeps the Vietnamese and English language files in step with each other and with the code. */
class LangFilesTest {
    private static final Path LANG = Path.of("src/main/resources/assets/teamadvisor/lang");
    private static final Pattern ENTRY = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d+\\$)?[sdf]");
    // a complete key written in the code, not the start of one that is built with +
    private static final Pattern KEY_IN_CODE = Pattern.compile("\"(teamadvisor\\.[a-z0-9_.]+)\"(?!\\s*\\+)");

    private static Map<String, String> read(String lang) throws IOException {
        String text = Files.readString(LANG.resolve(lang + ".json"), StandardCharsets.UTF_8);
        Map<String, String> out = new LinkedHashMap<>();
        Matcher m = ENTRY.matcher(text);
        while (m.find()) out.put(m.group(1), m.group(2));
        return out;
    }

    private static List<String> placeholders(String s) {
        List<String> out = new ArrayList<>();
        Matcher m = PLACEHOLDER.matcher(s);
        while (m.find()) out.add(m.group());
        Collections.sort(out);
        return out;
    }

    @Test
    void bothLanguagesHaveTheSameKeys() throws IOException {
        Map<String, String> en = read("en_us"), vi = read("vi_vn");
        assertFalse(en.isEmpty());
        Set<String> onlyEn = new TreeSet<>(en.keySet());
        onlyEn.removeAll(vi.keySet());
        Set<String> onlyVi = new TreeSet<>(vi.keySet());
        onlyVi.removeAll(en.keySet());
        assertTrue(onlyEn.isEmpty(), "missing in vi_vn.json: " + onlyEn);
        assertTrue(onlyVi.isEmpty(), "missing in en_us.json: " + onlyVi);
    }

    @Test
    void translationsKeepTheSamePlaceholders() throws IOException {
        Map<String, String> en = read("en_us"), vi = read("vi_vn");
        for (Map.Entry<String, String> e : en.entrySet()) {
            if (!vi.containsKey(e.getKey())) continue;
            assertEquals(placeholders(e.getValue()), placeholders(vi.get(e.getKey())), e.getKey());
        }
    }

    @Test
    void everyTypeHasAName() throws IOException {
        for (String lang : List.of("en_us", "vi_vn")) {
            Map<String, String> t = read(lang);
            for (String type : TypeChart.TYPES) {
                assertTrue(t.containsKey("teamadvisor.type." + type), lang + " has no name for " + type);
            }
        }
    }

    @Test
    void keysWrittenInTheCodeExist() throws IOException {
        Map<String, String> en = read("en_us");
        Set<String> missing = new TreeSet<>();
        List<Path> files;
        try (Stream<Path> s = Files.walk(Path.of("src/main/java"))) {
            files = s.filter(p -> p.toString().endsWith(".java")).toList();
        }
        assertFalse(files.isEmpty());
        for (Path f : files) {
            Matcher m = KEY_IN_CODE.matcher(Files.readString(f, StandardCharsets.UTF_8));
            while (m.find()) {
                String key = m.group(1);
                if (key.endsWith(".json")) continue; // the config file name, not a text key
                if (!en.containsKey(key)) missing.add(key + " (" + f.getFileName() + ")");
            }
        }
        assertTrue(missing.isEmpty(), "keys used in the code but missing in en_us.json: " + missing);
    }
}
