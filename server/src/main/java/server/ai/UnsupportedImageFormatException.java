package server.ai;

public class UnsupportedImageFormatException extends RuntimeException {

    public UnsupportedImageFormatException(String fileName) {
        super("Файл " + fileName + " не є зображенням JPEG або PNG");
    }
}
