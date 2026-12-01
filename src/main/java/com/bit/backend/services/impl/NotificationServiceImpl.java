package com.bit.backend.services.impl;

import com.bit.backend.dtos.NotificationDto;
import com.bit.backend.entities.NotificationEntity;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.NotificationMapper;
import com.bit.backend.repositories.NotificationRepository;
import com.bit.backend.repositories.ParentRepository;
import com.bit.backend.repositories.StaffRepository;
import com.bit.backend.services.NotificationServiceI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationServiceImpl implements NotificationServiceI {

    private final NotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;
    private final ParentRepository parentRepository;
    private final StaffRepository staffRepository;

    public NotificationServiceImpl(NotificationRepository notificationRepository,
                                   NotificationMapper notificationMapper,
                                   ParentRepository parentRepository,
                                   StaffRepository staffRepository) {
        this.notificationRepository = notificationRepository;
        this.notificationMapper = notificationMapper;
        this.parentRepository = parentRepository;
        this.staffRepository = staffRepository;
    }

    private static AppException invalid(String message) {
        return new AppException(message, HttpStatus.BAD_REQUEST);
    }

    private static String requiredText(String value, int min, int max, String label) {
        String text = value == null ? "" : value.trim();
        if (text.length() < min || text.length() > max) {
            throw invalid(label + " must contain " + min + " to " + max + " characters.");
        }
        return text;
    }

    @Override
    @Transactional
    public NotificationDto addNotification(NotificationDto notificationDto) {
        validateNotification(notificationDto);
        NotificationEntity entity = notificationMapper.toNotificationEntity(notificationDto);
        entity.setId(null);

        entity.setSentDate(LocalDateTime.now());

        if (entity.getReadStatus() == null) {
            entity.setReadStatus(false);
        }

        return notificationMapper.toNotificationDto(
                notificationRepository.save(entity)
        );
    }

    @Override
    public List<NotificationDto> getAllNotifications() {
        return notificationMapper.toNotificationDtoList(
                notificationRepository.findAll()
        );
    }

    @Override
    public Page<NotificationDto> getNotificationsPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "id"));
        return notificationRepository.findAll(pageable).map(notificationMapper::toNotificationDto);
    }

    @Override
    public NotificationDto getNotificationById(long id) {
        NotificationEntity entity = notificationRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Notification not found", HttpStatus.NOT_FOUND
                ));

        return notificationMapper.toNotificationDto(entity);
    }

    @Override
    @Transactional
    public NotificationDto updateNotification(
            long id,
            NotificationDto notificationDto) {
        NotificationEntity existing = notificationRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Notification not found", HttpStatus.NOT_FOUND
                ));

        validateNotification(notificationDto);
        existing.setRecipientId(notificationDto.getRecipientId());
        existing.setRecipientType(notificationDto.getRecipientType());
        existing.setMessage(notificationDto.getMessage());
        existing.setType(notificationDto.getType());
        if (notificationDto.getReadStatus() != null) {
            existing.setReadStatus(notificationDto.getReadStatus());
        }

        return notificationMapper.toNotificationDto(
                notificationRepository.save(existing)
        );
    }

    private void validateNotification(NotificationDto dto) {
        if (dto == null) {
            throw new AppException("Notification details are required.", HttpStatus.BAD_REQUEST);
        }
        if (dto.getRecipientId() == null || dto.getRecipientId() <= 0) {
            throw new AppException("A valid notification recipient is required.", HttpStatus.BAD_REQUEST);
        }

        String recipientType = requiredText(dto.getRecipientType(), 1, 10, "Recipient type");
        if ("Parent".equals(recipientType)) {
            if (!parentRepository.existsById(dto.getRecipientId())) {
                throw new AppException("The selected parent recipient does not exist.", HttpStatus.BAD_REQUEST);
            }
        } else if ("Staff".equals(recipientType)) {
            if (!staffRepository.existsByUser_Id(dto.getRecipientId())) {
                throw new AppException("The selected staff recipient does not have a linked staff user account.", HttpStatus.BAD_REQUEST);
            }
        } else {
            throw new AppException("Recipient type must be Parent or Staff.", HttpStatus.BAD_REQUEST);
        }
        dto.setRecipientType(recipientType);

        String type = requiredText(dto.getType(), 2, 50, "Notification type");
        if (!List.of("General Update", "Fee Reminder", "Incident Alert", "Pickup Late").contains(type)) {
            throw new AppException("Select a valid notification type.", HttpStatus.BAD_REQUEST);
        }
        dto.setType(type);
        dto.setMessage(requiredText(dto.getMessage(), 1, 255, "Notification message"));
    }

    @Override
    @Transactional
    public NotificationDto deleteNotification(long id) {
        NotificationEntity existing = notificationRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Notification not found", HttpStatus.NOT_FOUND
                ));

        NotificationDto dto = notificationMapper.toNotificationDto(existing);
        notificationRepository.delete(existing);

        return dto;
    }

}