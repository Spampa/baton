package it.unibg.baton.core.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileWriterBlockTest {

	@TempDir
	Path tempDir;

	private Path fakeUserHome;
	private FileWriterBlock block;

	@BeforeEach
	void setUp() throws Exception {
		fakeUserHome = tempDir.resolve("userHome");
		Files.createDirectories(fakeUserHome);
		block = new FileWriterBlock(fakeUserHome);
	}

	@Test
	void testSuccessfulWrite() throws Exception {
		String contentToTest = "Contenuto generato dal test di Baton";

		Map<String, Object> result = block.run(Map.of(
				"filePath", tempDir.toString(),
				"fileName", "test_output.txt",
				"ContentToWrite", contentToTest
		));

		Path expectedPath = tempDir.resolve("test_output.txt");
		assertTrue(result.isEmpty(), "Il risultato deve essere una mappa vuota ({})");
		assertTrue(Files.exists(expectedPath), "Il file dovrebbe esistere nel percorso specificato");
		assertEquals(contentToTest, Files.readString(expectedPath));
	}

	@Test
	void testValidation_MissingFilePathThrowsValidationException() {
		assertThrows(ValidationException.class, () -> block.run(Map.of(
				"fileName", "test_output.txt",
				"ContentToWrite", "Contenuto"
		)));
	}

	@Test
	void testValidation_MissingFileNameThrowsValidationException() {
		assertThrows(ValidationException.class, () -> block.run(Map.of(
				"filePath", tempDir.toString(),
				"ContentToWrite", "Contenuto"
		)));
	}

	@Test
	void testValidation_MissingContentThrowsValidationException() {
		assertThrows(ValidationException.class, () -> block.run(Map.of(
				"filePath", tempDir.toString(),
				"fileName", "test_output.txt"
		)));
	}

	@Test
	void testFallback_FolderDoesNotExist() throws Exception {
		String invalidDir = tempDir.resolve("cartella_inventata").toString();
		String contentToTest = "Contenuto salvato nel fallback";

		Map<String, Object> result = block.run(Map.of(
				"filePath", invalidDir,
				"fileName", "baton_test_output.txt",
				"ContentToWrite", contentToTest
		));

		Path expectedFallbackPath = fakeUserHome.resolve("baton_test_output.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedFallbackPath));
		assertEquals(contentToTest, Files.readString(expectedFallbackPath));
	}

	@Test
	void testFallback_RootDirectoryIsRedirected() throws Exception {
		String rootDir = tempDir.getRoot().toString();
		String contentToTest = "Non deve mai scrivere nella root direttamente";

		Map<String, Object> result = block.run(Map.of(
				"filePath", rootDir,
				"fileName", "baton_root_test.txt",
				"ContentToWrite", contentToTest
		));

		Path expectedFallbackPath = fakeUserHome.resolve("baton_root_test.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedFallbackPath));
		assertEquals(contentToTest, Files.readString(expectedFallbackPath));
	}

	@Test
	void testFallback_RelativePathIsRedirected() throws Exception {
		String contentToTest = "Percorso relativo reindirizzato al fallback";

		Map<String, Object> result = block.run(Map.of(
				"filePath", "cartella_relativa",
				"fileName", "relativo.txt",
				"ContentToWrite", contentToTest
		));

		Path expectedFallbackPath = fakeUserHome.resolve("relativo.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedFallbackPath));
		assertEquals(contentToTest, Files.readString(expectedFallbackPath));
	}

	@Test
	void testFileName_OnlyNumberWithoutExtensionAddsTxt() throws Exception {
		String contentToTest = "Risultato numerico";

		Map<String, Object> result = block.run(Map.of(
				"filePath", tempDir.toString(),
				"fileName", "42",
				"ContentToWrite", contentToTest
		));

		Path expectedPath = tempDir.resolve("42.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedPath));
		assertEquals(contentToTest, Files.readString(expectedPath));
	}

	@Test
	void testFileName_DecimalNumberAndPathSegmentsAreSanitized() throws Exception {
		String contentToTest = "Test numero decimale";

		Map<String, Object> result = block.run(Map.of(
				"filePath", tempDir.toString(),
				"fileName", "cartella_finta/3.14",
				"ContentToWrite", contentToTest
		));

		Path expectedPath = tempDir.resolve("3.14.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedPath));
		assertEquals(contentToTest, Files.readString(expectedPath));
	}

	@Test
	void testValidation_BlankInputsThrowValidationException() {
		assertThrows(ValidationException.class, () -> block.run(Map.of(
				"filePath", "   ",
				"fileName", "test_output.txt",
				"ContentToWrite", "Contenuto"
		)));

		assertThrows(ValidationException.class, () -> block.run(Map.of(
				"filePath", tempDir.toString(),
				"fileName", "   ",
				"ContentToWrite", "Contenuto"
		)));
	}

	@Test
	void testFallback_InvalidFileNameSanitizedToEmptyUsesOutputTxt() throws Exception {
		String contentToTest = "Nome file ripulito completamente";

		Map<String, Object> result = block.run(Map.of(
				"filePath", "cartella_non_valida",
				"fileName", "...",
				"ContentToWrite", contentToTest
		));

		Path expectedPath = fakeUserHome.resolve("output.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedPath));
		assertEquals(contentToTest, Files.readString(expectedPath));
	}
	
	@Test
	void testWriteError_ValidReadOnlyFileThrowsException() throws Exception {
		Path readOnlyFile = tempDir.resolve("sola_lettura.txt");
		Files.writeString(readOnlyFile, "originale");
		assertTrue(readOnlyFile.toFile().setReadOnly());

		try {
			IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
					block.run(Map.of(
							"filePath", tempDir.toString(),
							"fileName", "sola_lettura.txt",
							"ContentToWrite", "nuovo contenuto"
					))
			);
			assertTrue(ex.getMessage().startsWith("Error writing to file:"));
		} finally {
			readOnlyFile.toFile().setWritable(true);
		}
	}
}