package com.suprith.chatconnect.service;

public interface UserStatusService {

    void online(String email);

    void offline(String email);

}