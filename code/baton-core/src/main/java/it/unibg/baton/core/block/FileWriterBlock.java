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

    private static final String FILE_PATH = "filePath";
    private static final String FILE_NAME = "fileName";
    private static final String CONTENT_TO_WRITE = "ContentToWrite";
    private static final String DEFAULT_FILE_NAME = "output.txt";

    private static final TextField filePathField =
            new TextField(FILE_PATH, "Directory path where the file will be written", true);
    private static final TextField fileNameField =
            new TextField(FILE_NAME, "Name of the file to write", true);
    private static final TextField contentField =
            new TextField(CONTENT_TO_WRITE, "Content to write to the file", true);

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
        String filePathStr = in.getText(FILE_PATH);
        String fileNameStr = in.getText(FILE_NAME);
        String content = in.getText(CONTENT_TO_WRITE);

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

        Path fallbackPath = fallbackDir.resolve(sanitizedFileName);
        if (Files.isDirectory(fallbackPath)) {
            throw new IllegalStateException("Target path is an existing directory: " + fallbackPath);
        }
        return fallbackPath;
    }

    private String sanitizeFileName(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) {
            return DEFAULT_FILE_NAME;
        }

        // Prende solo l'ultimo segmento dopo eventuali / o \ per evitare path traversal (es. ../file.txt)
        String trimmed = rawInput.trim().replaceAll("[\\\\/]+$", "");
        int lastSep = Math.max(trimmed.lastIndexOf('/'), trimmed.lastIndexOf('\\'));
        String candidate = (lastSep >= 0) ? trimmed.substring(lastSep + 1) : trimmed;

        // Ripulisce caratteri di controllo, caratteri non ammessi su Windows/POSIX e punti finali isolati
        String sanitized = candidate.replaceAll("[\\x00-\\x1F\\\\/:*?\"<>|]", "_")
                                    .replaceAll("\\.+$", "")
                                    .trim();
        if (sanitized.isEmpty()) {
            return DEFAULT_FILE_NAME;
        }

        // Evita nomi riservati su Windows (CON, PRN, AUX, NUL, COM1-9, LPT1-9)
        String baseName = sanitized.contains(".")
                ? sanitized.substring(0, sanitized.indexOf('.'))
                : sanitized;
        if (baseName.matches("(?i)^(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])$")) {
            sanitized = "_" + sanitized;
        }

        // Aggiunge .txt se manca un'estensione vera (non scambia "3.14" per un'estensione)
        if (!sanitized.matches(".*\\.[a-zA-Z][a-zA-Z0-9]{0,4}$")) {
            sanitized += ".txt";
        }
        return sanitized;
    }
}