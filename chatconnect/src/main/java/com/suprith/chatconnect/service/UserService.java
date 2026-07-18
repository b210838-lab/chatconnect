package com.suprith.chatconnect.service;

import com.suprith.chatconnect.dto.request.RegisterRequest;

public interface UserService {

    void register(RegisterRequest request);

}