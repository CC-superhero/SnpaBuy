package com.snapbuy.service;

import com.snapbuy.dto.AuthDtos;
import com.snapbuy.dto.Requests;
import com.snapbuy.dto.UserListRow;
import java.util.List;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

public interface UserService {
    List<UserListRow> users(Long inviterId, String keyword, String nickname, String phone, String status);

    AuthDtos.UserView user(Long id);

    AuthDtos.UserView editUser(Long id, Requests.UserEdit input, Map<String, MultipartFile> files);

    AuthDtos.UserView setBanned(Long id, boolean banned);

    void deleteUser(Long id);
}
