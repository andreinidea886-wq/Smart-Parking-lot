import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Stores replayable parking and staff operations in a CSV event log. */
public final class CsvDataStore {
    private static final int COLUMN_COUNT = 11;
    private static final String HEADER = "event_type,field_1,field_2,field_3,field_4,field_5,field_6,field_7,field_8,field_9,field_10";
    private final Path file;

    public CsvDataStore() {
        this(findProjectRoot().resolve("data").resolve("parking-records.csv"));
    }

    public CsvDataStore(Path file) {
        this.file = Validation.requireNonNull(file, "file").toAbsolutePath().normalize();
    }

    public Path getFile() { return file; }

    /** Loads validated event rows; a missing file represents a first run. */
    public List<List<String>> load() throws IOException {
        if (!Files.exists(file)) return new ArrayList<>();
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !HEADER.equals(lines.get(0))) {
            throw new IOException("CSV header is missing or invalid");
        }

        List<List<String>> events = new ArrayList<>();
        for (int index = 1; index < lines.size(); index++) {
            try {
                List<String> fields = parseRow(lines.get(index));
                if (fields.size() != COLUMN_COUNT || fields.get(0).trim().isEmpty()) {
                    throw new IllegalArgumentException("expected an event type and ten data columns");
                }
                List<String> decoded = new ArrayList<>(fields.size());
                for (String field : fields) decoded.add(unescapeText(field));
                events.add(Collections.unmodifiableList(decoded));
            } catch (IllegalArgumentException exception) {
                throw new IOException("Invalid CSV at line " + (index + 1) + ": "
                    + exception.getMessage(), exception);
            }
        }
        return events;
    }

    /** Writes event rows to a temporary file before replacing the saved CSV. */
    public void save(List<List<String>> events) throws IOException {
        List<List<String>> checkedEvents = Validation.requireNonNull(events, "events");
        Path parent = file.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temporaryFile = file.resolveSibling(file.getFileName() + ".tmp");
        List<String> output = new ArrayList<>();
        output.add(HEADER);
        for (List<String> event : checkedEvents) {
            List<String> checkedEvent = Validation.requireNonNull(event, "event");
            if (checkedEvent.isEmpty() || checkedEvent.size() > COLUMN_COUNT) {
                throw new IllegalArgumentException("CSV event must contain between one and eleven columns");
            }
            List<String> fields = new ArrayList<>(COLUMN_COUNT);
            for (String value : checkedEvent) {
                fields.add(csvField(escapeText(Validation.requireNonNull(value, "event field"))));
            }
            while (fields.size() < COLUMN_COUNT) fields.add("\"\"");
            output.add(String.join(",", fields));
        }
        try {
            Files.write(temporaryFile, output, StandardCharsets.UTF_8);
            try {
                Files.move(temporaryFile, file, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }

    private static List<String> parseRow(String row) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean closedQuote = false;
        for (int index = 0; index < row.length(); index++) {
            char character = row.charAt(index);
            if (quoted) {
                if (character == '"') {
                    if (index + 1 < row.length() && row.charAt(index + 1) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        quoted = false;
                        closedQuote = true;
                    }
                } else {
                    field.append(character);
                }
            } else if (character == ',' && closedQuote) {
                fields.add(field.toString());
                field.setLength(0);
                closedQuote = false;
            } else if (character == '"' && field.length() == 0 && !closedQuote) {
                quoted = true;
            } else {
                throw new IllegalArgumentException("unexpected character outside a quoted CSV field");
            }
        }
        if (quoted) throw new IllegalArgumentException("unterminated quoted CSV field");
        if (!closedQuote) throw new IllegalArgumentException("CSV row is incomplete");
        fields.add(field.toString());
        return fields;
    }

    private static String csvField(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static String escapeText(String value) {
        return value.replace("\\", "\\\\").replace("\r", "\\r").replace("\n", "\\n");
    }

    private static String unescapeText(String value) {
        StringBuilder result = new StringBuilder();
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character == '\\' && index + 1 < value.length()) {
                char escaped = value.charAt(++index);
                if (escaped == 'n') result.append('\n');
                else if (escaped == 'r') result.append('\r');
                else if (escaped == '\\') result.append('\\');
                else result.append('\\').append(escaped);
            } else {
                result.append(character);
            }
        }
        return result.toString();
    }

    private static Path findProjectRoot() {
        Path directory = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        for (Path candidate = directory; candidate != null; candidate = candidate.getParent()) {
            if (Files.isRegularFile(candidate.resolve("README.md"))
                    && Files.isDirectory(candidate.resolve("src").resolve("java"))) {
                return candidate;
            }
        }
        return directory;
    }
}
