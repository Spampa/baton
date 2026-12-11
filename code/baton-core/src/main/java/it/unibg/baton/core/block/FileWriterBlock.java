package it.unibg.baton.core.block;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import it.unibg.baton.core.field.TextField;

public class FileWriterBlock extends Block {

    private static final TextField filePathField = new TextField("filePath", "Path of the file to write", false);
    private static final TextField contentField = new TextField("ContentToWrite", "Content to write to the file", true);

    private final Path fallbackDir;

    public FileWriterBlock() {
        this(Path.of(System.getProperty("user.home")));
    }

    // Costruttore package-private per isolare i test in @TempDir senza toccare la home reale
    FileWriterBlock(Path fallbackDir) {
        super(
            "FileWriterBlock",
            "This block allows you to write a string to a file. If the file does not exist it will be created, "
            + "if it exists it will be overwritten. If path is omitted, it defaults to the user's Desktop. "
            + "If an invalid or root path is provided, it falls back to the current user's home directory.",
            List.of(filePathField, contentField),
            List.of()
        );
        this.fallbackDir = Objects.requireNonNull(fallbackDir, "fallbackDir must not be null");
    }

    @Override
    protected Map<String, Object> exec(Input in) {
        String filePathStr = in.getText("filePath");
        String content = in.getText("ContentToWrite");

        Path path = (filePathStr == null || filePathStr.isBlank())
                ? resolveDefaultPath()
                : resolveValidOrFallbackPath(filePathStr);

        try {
            Files.writeString(path, content);
            return Map.of();
        } catch (IOException e) {
            throw new IllegalStateException("Error writing to file: " + e.getMessage(), e);
        }
    }

    private Path resolveDefaultPath() {
        Path desktop = fallbackDir.resolve("Desktop");
        Path targetDir = Files.isDirectory(desktop) ? desktop : fallbackDir;
        return targetDir.resolve("output.txt");
    }

    private Path resolveValidOrFallbackPath(String filePathStr) {
        try {
            Path candidate = Path.of(filePathStr.trim());
            Path parent = candidate.getParent();
            boolean isRootDir = parent != null && parent.equals(candidate.getRoot());
            boolean validTarget = candidate.isAbsolute()
                    && parent != null
                    && !isRootDir
                    && Files.isDirectory(parent)
                    && !Files.isDirectory(candidate);
            if (validTarget) {
                return candidate;
            }
        } catch (InvalidPathException ignored) {
            // Sintassi non valida: passa al fallback nella cartella utente
        }
        return fallbackDir.resolve(extractFileName(filePathStr));
    }

    private String extractFileName(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) {
            return "output.txt";
        }
        // Prende l'ultimo segmento dopo eventuali / o \
        String trimmed = rawInput.trim().replaceAll("[\\\\/]+$", "");
        int lastSep = Math.max(trimmed.lastIndexOf('/'), trimmed.lastIndexOf('\\'));
        String candidate = (lastSep >= 0) ? trimmed.substring(lastSep + 1) : trimmed;

        // Ripulisce caratteri non ammessi nei nomi file su Windows e punti finali isolati
        String sanitized = candidate.replaceAll("[\\\\/:*?\"<>|]", "_")
                                    .replaceAll("\\.+$", "")
                                    .trim();
        if (sanitized.isEmpty()) {
            return "output.txt";
        }

        // Aggiunge .txt se manca un'estensione vera (non scambia "3.14" per un'estensione)
        if (!sanitized.matches(".*\\.[a-zA-Z][a-zA-Z0-9]{0,4}$")) {
            sanitized += ".txt";
        }
        return sanitized;
    }
}