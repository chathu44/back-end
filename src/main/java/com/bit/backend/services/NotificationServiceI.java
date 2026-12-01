package com.bit.backend.services;

import com.bit.backend.dtos.NotificationDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface NotificationServiceI {

    NotificationDto addNotification(NotificationDto notificationDto);

    List<NotificationDto> getAllNotifications();

    Page<NotificationDto> getNotificationsPage(int page, int size);

    NotificationDto getNotificationById(long id);

    NotificationDto updateNotification(long id, NotificationDto notificationDto);

    NotificationDto deleteNotification(long id);
}