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

    private static final TextField filePathField = new TextField("filePath", "Directory path where the file will be written", true);
    private static final TextField fileNameField = new TextField("fileName", "Name of the file to write", true);
    private static final TextField contentField = new TextField("ContentToWrite", "Content to write to the file", true);

    private final Path fallbackDir;

    public FileWriterBlock() {
        this(Path.of(System.getProperty("user.home")));
    }

    // Costruttore package-private per isolare i test in @TempDir senza toccare la home reale
    FileWriterBlock(Path fallbackDir) {
        super(
            "FileWriterBlock",
            "This block allows you to write a string to a file. Both the destination directory path and the file name are required. "
            + "If the file does not exist it will be created, if it exists it will be overwritten. "
            + "If an invalid or root directory path is provided, it falls back to the current user's home directory.",
            List.of(filePathField, fileNameField, contentField),
            List.of()
        );
        this.fallbackDir = Objects.requireNonNull(fallbackDir, "fallbackDir must not be null");
    }

    @Override
    protected Map<String, Object> exec(Input in) {
        String filePathStr = in.getText("filePath");
        String fileNameStr = in.getText("fileName");
        String content = in.getText("ContentToWrite");

        Path path = resolveTargetPath(filePathStr, fileNameStr);

        try {
            Files.writeString(path, content);
            return Map.of();
        } catch (IOException e) {
            throw new IllegalStateException("Error writing to file: " + e.getMessage(), e);
        }
    }

    private Path resolveTargetPath(String dirPathStr, String fileNameStr) {
        String sanitizedFileName = sanitizeFileName(fileNameStr);

        if (dirPathStr != null && !dirPathStr.isBlank()) {
            try {
                Path dir = Path.of(dirPathStr.trim()).normalize();
                boolean isRootDir = dir.equals(dir.getRoot());
                if (dir.isAbsolute() && !isRootDir && Files.isDirectory(dir)) {
                    Path candidate = dir.resolve(sanitizedFileName);
                    if (!Files.isDirectory(candidate)) {
                        return candidate;
                    }
                }
            } catch (InvalidPathException ignored) {
                // Sintassi non valida: passa al fallback nella cartella utente
            }
        }

        return fallbackDir.resolve(sanitizedFileName);
    }

    private String sanitizeFileName(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) {
            return "output.txt";
        }
        // Prende l'ultimo segmento dopo eventuali / o \ per evitare path traversal nel nome file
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