package server.web;

import server.devices.AccessRole;

import java.util.UUID;

record AccessRow(UUID userId, String email, String name, AccessRole role) {
}
