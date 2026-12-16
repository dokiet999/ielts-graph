package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class WsTicketResponse {
    private String ticket;
    private int expiresInSeconds;
}
