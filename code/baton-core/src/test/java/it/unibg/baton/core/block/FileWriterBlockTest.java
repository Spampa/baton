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
		Path filePath = tempDir.resolve("test_output.txt");
		String contentToTest = "Contenuto generato dal test di Baton";

		Map<String, Object> result = block.run(Map.of(
				"filePath", filePath.toString(),
				"ContentToWrite", contentToTest
		));

		assertTrue(result.isEmpty(), "Il risultato deve essere una mappa vuota ({})");
		assertTrue(Files.exists(filePath), "Il file dovrebbe esistere nel percorso specificato");
		assertEquals(contentToTest, Files.readString(filePath));
	}

	@Test
	void testDefaultPath_WritesToDesktopWhenPresent() throws Exception {
		Path desktopDir = fakeUserHome.resolve("Desktop");
		Files.createDirectories(desktopDir);

		String contentToTest = "Contenuto su Desktop";
		Map<String, Object> result = block.run(Map.of(
				"ContentToWrite", contentToTest
		));

		Path expectedPath = desktopDir.resolve("output.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedPath));
		assertEquals(contentToTest, Files.readString(expectedPath));
	}

	@Test
	void testDefaultPath_FallsBackToHomeWhenDesktopMissing() throws Exception {
		String contentToTest = "Contenuto nella home senza Desktop";
		Map<String, Object> result = block.run(Map.of(
				"ContentToWrite", contentToTest
		));

		Path expectedPath = fakeUserHome.resolve("output.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedPath));
		assertEquals(contentToTest, Files.readString(expectedPath));
	}

	@Test
	void testFallback_FolderDoesNotExist() throws Exception {
		String invalidPath = tempDir.resolve("cartella_inventata/baton_test_output.txt").toString();
		String contentToTest = "Contenuto salvato nel fallback";

		Map<String, Object> result = block.run(Map.of(
				"filePath", invalidPath,
				"ContentToWrite", contentToTest
		));

		Path expectedFallbackPath = fakeUserHome.resolve("baton_test_output.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedFallbackPath));
		assertEquals(contentToTest, Files.readString(expectedFallbackPath));
	}

	@Test
	void testFallback_RootCDirectlyIsRedirected() throws Exception {
		String contentToTest = "Non deve mai scrivere in C:\\ direttamente";

		Map<String, Object> result = block.run(Map.of(
				"filePath", "C:\\baton_root_test.txt",
				"ContentToWrite", contentToTest
		));

		Path expectedFallbackPath = fakeUserHome.resolve("baton_root_test.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedFallbackPath));
		assertEquals(contentToTest, Files.readString(expectedFallbackPath));
	}

	@Test
	void testFallback_OnlyNumberWithoutExtension() throws Exception {
		String contentToTest = "Risultato numerico";

		Map<String, Object> result = block.run(Map.of(
				"filePath", "42",
				"ContentToWrite", contentToTest
		));

		Path expectedFallbackPath = fakeUserHome.resolve("42.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedFallbackPath));
		assertEquals(contentToTest, Files.readString(expectedFallbackPath));
	}

	@Test
	void testFallback_DecimalNumber() throws Exception {
		String contentToTest = "Test numero decimale";

		Map<String, Object> result = block.run(Map.of(
				"filePath", "cartella_finta/3.14",
				"ContentToWrite", contentToTest
		));

		Path expectedFallbackPath = fakeUserHome.resolve("3.14.txt");
		assertTrue(result.isEmpty());
		assertTrue(Files.exists(expectedFallbackPath));
		assertEquals(contentToTest, Files.readString(expectedFallbackPath));
	}

	@Test
	void testWriteError_ValidReadOnlyFileThrowsException() throws Exception {
		Path readOnlyFile = tempDir.resolve("sola_lettura.txt");
		Files.writeString(readOnlyFile, "originale");
		assertTrue(readOnlyFile.toFile().setReadOnly());

		try {
			IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
					block.run(Map.of(
							"filePath", readOnlyFile.toString(),
							"ContentToWrite", "nuovo contenuto"
					))
			);
			assertTrue(ex.getMessage().startsWith("Error writing to file:"));
		} finally {
			readOnlyFile.toFile().setWritable(true);
		}
	}
}