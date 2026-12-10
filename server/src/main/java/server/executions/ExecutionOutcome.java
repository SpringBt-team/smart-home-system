package server.executions;

public record ExecutionOutcome(Status status, String message) {

    public enum Status {
        SUCCESS,
        REJECTED
    }

    public static ExecutionOutcome success(String message) {
        return new ExecutionOutcome(Status.SUCCESS, message);
    }

    public static ExecutionOutcome rejected(String message) {
        return new ExecutionOutcome(Status.REJECTED, message);
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }
}
