package pro.kayouba.sharevault.service;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Détermine le type réel d'un fichier à partir de ses premiers octets, sans faire confiance au type déclaré
 * par le client. Seuls les types de la liste blanche sont reconnus.
 */
@Component
public class FileTypeDetector {

    public static final int HEADER_SIZE = 8192;
    public static final String DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static final String TEXT = "text/plain";

    private static final byte[] PDF_SIGNATURE = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] ZIP_SIGNATURE = {'P', 'K', 3, 4};

    /**
     * @param header       premiers octets du fichier (au plus {@link #HEADER_SIZE})
     * @param declaredType type MIME annoncé par le client, utilisé seulement pour lever les ambiguïtés
     * @return le type MIME retenu, ou vide si le fichier n'est pas autorisé
     */
    public Optional<String> detect(byte[] header, String declaredType) {
        if (startsWith(header, PDF_SIGNATURE)) {
            return Optional.of("application/pdf");
        }
        if (startsWith(header, PNG_SIGNATURE)) {
            return Optional.of("image/png");
        }
        if (startsWith(header, JPEG_SIGNATURE)) {
            return Optional.of("image/jpeg");
        }
        if (startsWith(header, ZIP_SIGNATURE)) {
            return DOCX.equals(declaredType) ? Optional.of(DOCX) : Optional.empty();
        }
        if (TEXT.equals(declaredType) && isUtf8Text(header)) {
            return Optional.of(TEXT);
        }
        return Optional.empty();
    }

    private static boolean startsWith(byte[] header, byte[] signature) {
        if (header.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (header[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean isUtf8Text(byte[] header) {
        for (byte b : header) {
            if (b == 0) {
                return false;
            }
        }
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        // endOfInput = false : un caractère multi-octets coupé en fin d'en-tête n'est pas une erreur.
        return !decoder.decode(ByteBuffer.wrap(header), CharBuffer.allocate(header.length), false).isError();
    }
}
