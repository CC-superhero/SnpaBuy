package com.snapbuy.modules.system.controller;

import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.modules.system.dto.UserListRow;
import com.snapbuy.modules.system.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class UserController {
    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @PostMapping("/admin/users")
    public List<UserListRow> users(@Valid @RequestBody Requests.UserFilter filter) {
        return service.users(filter.inviterId(), filter.keyword(), filter.nickname(), filter.phone(),
                filter.status());
    }

    @PostMapping("/admin/users/detail")
    public AuthDtos.UserView user(@Valid @RequestBody Requests.Id request) {
        return service.user(request.id());
    }

    @PostMapping(value = "/admin/users/update", consumes = "application/json")
    public AuthDtos.UserView editUser(@Valid @RequestBody Requests.Target<Requests.UserEdit> request) {
        return service.editUser(request.id(), request.data(), Map.of());
    }

    @PostMapping(value = "/admin/users/update", consumes = "multipart/form-data")
    public AuthDtos.UserView editUser(@Valid @RequestPart("profile") Requests.Target<Requests.UserEdit> request,
                                      @RequestParam Map<String, MultipartFile> files) {
        return service.editUser(request.id(), request.data(), files);
    }

    @PostMapping("/admin/users/delete")
    public Map<String, Boolean> deleteUser(@Valid @RequestBody Requests.Id request) {
        service.deleteUser(request.id());
        return Map.of("success", true);
    }

    @PostMapping("/admin/users/ban")
    public AuthDtos.UserView ban(@Valid @RequestBody Requests.Id request) {
        return service.setBanned(request.id(), true);
    }

    @PostMapping("/admin/users/activate")
    public AuthDtos.UserView activate(@Valid @RequestBody Requests.Id request) {
        return service.setBanned(request.id(), false);
    }
}
