package server.users.internal;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.actuate.endpoint.InvalidEndpointRequestException;
import org.springframework.boot.actuate.endpoint.annotation.DeleteOperation;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.Selector;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.boot.actuate.endpoint.web.WebEndpointResponse;
import org.springframework.stereotype.Component;
import server.users.UserNotFoundException;
import server.users.UserService;

import java.util.List;
import java.util.UUID;

@Component
@Endpoint(id = "users")
public class UserAdminEndpoint {

    private final UserService userService;

    UserAdminEndpoint(UserService userService) {
        this.userService = userService;
    }

    @ReadOperation
    public List<UserResponse> users(@Nullable String query) {
        return userService.findAll(query).stream().map(UserResponse::from).toList();
    }

    @ReadOperation
    public WebEndpointResponse<UserResponse> user(@Selector UUID id) {
        try {
            return new WebEndpointResponse<>(UserResponse.from(userService.findById(id)));
        } catch (UserNotFoundException _) {
            return new WebEndpointResponse<>(WebEndpointResponse.STATUS_NOT_FOUND);
        }
    }

    @WriteOperation
    public WebEndpointResponse<UserResponse> rename(@Selector UUID id, String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidEndpointRequestException("Ім'я є обов'язковим", "Некоректне ім'я");
        }
        try {
            return new WebEndpointResponse<>(UserResponse.from(userService.rename(id, name.strip())));
        } catch (UserNotFoundException _) {
            return new WebEndpointResponse<>(WebEndpointResponse.STATUS_NOT_FOUND);
        }
    }

    @DeleteOperation
    public WebEndpointResponse<Void> delete(@Selector UUID id) {
        try {
            userService.delete(id);
            return new WebEndpointResponse<>(WebEndpointResponse.STATUS_NO_CONTENT);
        } catch (UserNotFoundException _) {
            return new WebEndpointResponse<>(WebEndpointResponse.STATUS_NOT_FOUND);
        }
    }
}
