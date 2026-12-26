package com.snapbuy.dto;

import jakarta.validation.constraints.NotBlank;
import com.snapbuy.entity.UserAccount;

public final class AuthDtos {
    private AuthDtos() { }
    public record RegisterRequest(@NotBlank String phone, @NotBlank String verificationCode,
                                  @NotBlank String password, @NotBlank String nickname,
                                  @NotBlank String inviteCode, String fullName, String address,
                                  String bankCard, String wechatCode, String alipayCode,
                                  String avatarUrl, String idCard) { }
    public record LoginRequest(@NotBlank String phone, @NotBlank String password) { }
    public record AuthResult(String token, UserView user) { }
    public record UserView(Long id, String phone, String nickname, String inviteCode, Long inviterId,
                           String role, boolean banned, boolean deleted, java.math.BigDecimal points,
                           String fullName, String address, String bankCard, String wechatCode,
                           String alipayCode, String avatarUrl, String idCard) {
        public static UserView from(UserAccount user) {
            return new UserView(user.getId(), user.getPhone(), user.getNickname(), user.getInviteCode(), user.getInviterId(),
                    user.getRole(), user.isBanned(), user.isDeleted(), user.getPoints(), user.getFullName(), user.getAddress(), user.getBankCard(),
                    user.getWechatCode(), user.getAlipayCode(), user.getAvatarUrl(), user.getIdCard());
        }
    }
}
