package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class FileTypeDetectorTest {

    private static final byte[] PDF = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0};
    private static final byte[] ZIP = {'P', 'K', 3, 4, 20, 0};
    private static final byte[] WINDOWS_EXE = {'M', 'Z', (byte) 0x90, 0, 3, 0};

    private final FileTypeDetector detector = new FileTypeDetector();

    @Test
    void detectsSignaturesWhateverTheDeclaredType() {
        assertThat(detector.detect(PDF, "application/octet-stream")).contains("application/pdf");
        assertThat(detector.detect(PNG, null)).contains("image/png");
        assertThat(detector.detect(JPEG, "image/png")).contains("image/jpeg");
    }

    @Test
    void rejectsExecutableDisguisedAsPdf() {
        assertThat(detector.detect(WINDOWS_EXE, "application/pdf")).isEmpty();
    }

    @Test
    void acceptsZipOnlyWhenDeclaredAsDocx() {
        assertThat(detector.detect(ZIP, FileTypeDetector.DOCX)).contains(FileTypeDetector.DOCX);
        assertThat(detector.detect(ZIP, "application/zip")).isEmpty();
    }

    @Test
    void acceptsUtf8TextDeclaredAsPlainText() {
        byte[] text = "Compte rendu : réunion d'équipe".getBytes(StandardCharsets.UTF_8);
        assertThat(detector.detect(text, "text/plain")).contains("text/plain");
    }

    @Test
    void acceptsTextWhoseHeaderCutsAMultibyteCharacter() {
        byte[] text = "abc é".getBytes(StandardCharsets.UTF_8);
        byte[] cut = Arrays.copyOf(text, text.length - 1);
        assertThat(detector.detect(cut, "text/plain")).contains("text/plain");
    }

    @Test
    void rejectsBinaryDeclaredAsText() {
        assertThat(detector.detect(new byte[] {'a', 0, 'b'}, "text/plain")).isEmpty();
        assertThat(detector.detect(new byte[] {(byte) 0xC3, 'x'}, "text/plain")).isEmpty();
    }

    @Test
    void rejectsTextNotDeclaredAsText() {
        assertThat(detector.detect("<script>".getBytes(StandardCharsets.UTF_8), "text/html")).isEmpty();
    }
}
