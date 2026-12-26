package com.snapbuy.dto;

import java.math.BigDecimal;

public record UserListRow(Long id, String nickname, String phone, boolean banned, boolean deleted,
                          BigDecimal points, String inviteCode, Long inviterId, String inviterNickname,
                          String role) { }
