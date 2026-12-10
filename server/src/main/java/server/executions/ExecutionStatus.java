package server.executions;

public enum ExecutionStatus {
    PENDING, RUNNING, SUCCESS, FAILED;

    public boolean canTransitionTo(ExecutionStatus next) {
        return switch (this) {
            case PENDING -> next == RUNNING;
            case RUNNING -> next == SUCCESS || next == FAILED;
            case SUCCESS, FAILED -> false;
        };
    }

    public boolean isTerminal() {
        return this == SUCCESS || this == FAILED;
    }
}
