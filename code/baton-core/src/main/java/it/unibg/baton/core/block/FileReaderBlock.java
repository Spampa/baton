package it.unibg.baton.core.block;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import it.unibg.baton.core.field.TextField;

public class FileReaderBlock extends Block {

	private static final String PATH = "path";
	private static final String CONTENT = "content";

	private static final TextField pathField =
			new TextField(PATH, "Path of the file to read", true);
	private static final TextField contentField =
			new TextField(CONTENT, "Text content read from the file (omitted if the file is empty)", false);

	public FileReaderBlock() {
		super(
				"FileReaderBlock",
				"Reads the content of a file from the given path and returns it as a string. "
						+ "If the file is empty, no content output is produced.",
				List.of(pathField),
				List.of(contentField)
		);
	}

	@Override
	protected Map<String, Object> exec(Input in) {
		String rawPath = in.getText(PATH);
		if (rawPath == null || rawPath.isBlank()) {
			throw new IllegalArgumentException("File path must not be blank");
		}

		Path path;
		try {
			path = Path.of(rawPath.trim()).normalize();
		} catch (InvalidPathException e) {
			throw new IllegalArgumentException("Invalid file path: " + rawPath, e);
		}

		if (!Files.exists(path)) {
			throw new IllegalArgumentException("File does not exist: " + path);
		}
		if (!Files.isRegularFile(path)) {
			throw new IllegalArgumentException("Path is not a regular file: " + path);
		}

		try {
			String content = Files.readString(path, StandardCharsets.UTF_8);
			if (content.isBlank()) {
				return Map.of();
			}
			return Map.of(CONTENT, content);
		} catch (IOException e) {
			throw new IllegalStateException("Error reading file: " + e.getMessage(), e);
		}
	}
}