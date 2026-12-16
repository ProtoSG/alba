package pe.edu.unmsm.tamizaje.consent;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Loads the consent text of a version from classpath:consent/consent-{version}.es.md. */
@Component
public class ConsentDocuments {
    public record Document(String version, String purpose, String dataProcessed, String voluntary,
                           String howToRevoke, String body) {}

    public Document load(String version) {
        if (!version.matches("[0-9A-Za-z._-]+")) throw new IllegalStateException("Invalid consent version");
        ClassPathResource res = new ClassPathResource("consent/consent-" + version + ".es.md");
        String text;
        try (InputStream in = res.getInputStream()) {
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Consent text for version " + version + " not found on the classpath");
        }
        Map<String, String> sections = new LinkedHashMap<>();
        String current = null;
        StringBuilder sb = new StringBuilder();
        for (String line : text.split("\\R")) {
            if (line.startsWith("# ")) {
                if (current != null) sections.put(current, sb.toString().trim());
                current = line.substring(2).trim();
                sb.setLength(0);
            } else {
                sb.append(line).append('\n');
            }
        }
        if (current != null) sections.put(current, sb.toString().trim());
        return new Document(version, sections.getOrDefault("Finalidad", ""),
                sections.getOrDefault("Datos tratados", ""), sections.getOrDefault("Voluntariedad", ""),
                sections.getOrDefault("Cómo revocar", ""), text.trim());
    }
}
