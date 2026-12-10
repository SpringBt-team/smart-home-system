package server.web;

import java.time.Instant;

record JournalRow(String commandName, String executedByEmail, Instant requestedAt, String args, String status, String message) {
}
