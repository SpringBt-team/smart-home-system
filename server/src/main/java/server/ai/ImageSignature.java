package server.ai;

import org.springframework.http.MediaType;

import java.util.Arrays;

public final class ImageSignature {

    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47};

    private ImageSignature() {
    }

    public static void requireJpegOrPng(String fileName, String contentType, byte[] image) {
        boolean jpeg = MediaType.IMAGE_JPEG_VALUE.equals(contentType) && startsWith(image, JPEG_SIGNATURE);
        boolean png = MediaType.IMAGE_PNG_VALUE.equals(contentType) && startsWith(image, PNG_SIGNATURE);
        if (!jpeg && !png) {
            throw new UnsupportedImageFormatException(fileName);
        }
    }

    private static boolean startsWith(byte[] data, byte[] signature) {
        return data.length >= signature.length
                && Arrays.equals(data, 0, signature.length, signature, 0, signature.length);
    }
}
