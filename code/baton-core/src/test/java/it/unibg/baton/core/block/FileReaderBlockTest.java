package it.unibg.baton.core.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileReaderBlockTest {

	@TempDir
	Path tempDir;

	@Test
	void exposesExpectedMetadataAndPorts() {
		FileReaderBlock block = new FileReaderBlock();

		assertEquals("FileReaderBlock", block.getName());
		assertFalse(block.getDescription().isBlank());
		assertTrue(block.input("path"));
		assertTrue(block.output("content"));
		assertFalse(block.input("unknown"));
		assertFalse(block.output("unknown"));

		assertTrue(block.getInputPort().getIndex().get("path").isRequired());
		assertFalse(block.getOutputPort().getIndex().get("content").isRequired());
	}

	@Test
	void readsFileContentAsString() throws IOException, ValidationException {
		Path file = tempDir.resolve("sample.txt");
		String expected = "Prima riga\nSeconda riga con caratteri speciali: àèìòù €";
		Files.writeString(file, expected, StandardCharsets.UTF_8);

		FileReaderBlock block = new FileReaderBlock();
		Map<String, Object> out = block.run(Map.of("path", file.toString()));

		String result = assertInstanceOf(String.class, out.get("content"));
		assertEquals(expected, result);
	}

	@Test
	void returnsEmptyOutputWhenFileIsEmpty() throws IOException, ValidationException {
		Path emptyFile = tempDir.resolve("empty.txt");
		Files.createFile(emptyFile);

		FileReaderBlock block = new FileReaderBlock();
		Map<String, Object> out = block.run(Map.of("path", emptyFile.toString()));

		assertTrue(out.isEmpty());
		assertFalse(out.containsKey("content"));
		assertNull(out.get("content"));
	}

	@Test
	void returnsEmptyOutputWhenFileContainsOnlyWhitespace() throws IOException, ValidationException {
		Path whitespaceFile = tempDir.resolve("spaces.txt");
		Files.writeString(whitespaceFile, "   \n\t  ", StandardCharsets.UTF_8);

		FileReaderBlock block = new FileReaderBlock();
		Map<String, Object> out = block.run(Map.of("path", whitespaceFile.toString()));

		assertTrue(out.isEmpty());
		assertNull(out.get("content"));
	}

	@Test
	void trimsWhitespaceAroundPath() throws IOException, ValidationException {
		Path file = tempDir.resolve("trimmed.txt");
		Files.writeString(file, "ciao", StandardCharsets.UTF_8);

		FileReaderBlock block = new FileReaderBlock();
		Map<String, Object> out = block.run(Map.of("path", "  " + file + "  "));

		assertEquals("ciao", out.get("content"));
	}

	@Test
	void throwsValidationExceptionWhenPathIsMissingNullEmptyOrBlank() {
		FileReaderBlock block = new FileReaderBlock();

		Map<String, Object> nullPath = new HashMap<>();
		nullPath.put("path", null);

		assertThrows(ValidationException.class, () -> block.run(Map.of()));
		assertThrows(ValidationException.class, () -> block.run(nullPath));
		assertThrows(ValidationException.class, () -> block.run(Map.of("path", "")));
		assertThrows(ValidationException.class, () -> block.run(Map.of("path", "   ")));
	}

	@Test
	void throwsIllegalArgumentExceptionWhenFileDoesNotExist() {
		FileReaderBlock block = new FileReaderBlock();
		Path missing = tempDir.resolve("missing.txt");

		assertThrows(IllegalArgumentException.class, () -> block.run(Map.of("path", missing.toString())));
	}

	@Test
	void throwsIllegalArgumentExceptionWhenPathIsDirectory() {
		FileReaderBlock block = new FileReaderBlock();

		assertThrows(IllegalArgumentException.class, () -> block.run(Map.of("path", tempDir.toString())));
	}

	@Test
	void throwsIllegalArgumentExceptionWhenPathSyntaxIsInvalid() {
		FileReaderBlock block = new FileReaderBlock();

		assertThrows(IllegalArgumentException.class, () -> block.run(Map.of("path", "invalid\0path.txt")));
	}
}