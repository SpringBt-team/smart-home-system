package server.devices;

public class LastOwnerRevocationException extends RuntimeException {
    public LastOwnerRevocationException() {
        super("Не можна відкликати доступ в останнього власника пристрою");
    }
}
