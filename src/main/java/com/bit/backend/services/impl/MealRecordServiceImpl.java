package com.bit.backend.services.impl;


import com.bit.backend.dtos.MealRecordDto;
import com.bit.backend.entities.ChildEntity;
import com.bit.backend.entities.MealPlanEntity;
import com.bit.backend.entities.MealRecordEntity;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.MealRecordMapper;
import com.bit.backend.repositories.ChildRepository;
import com.bit.backend.repositories.MealPlanRepository;
import com.bit.backend.repositories.MealRecordRepository;
import com.bit.backend.services.MealRecordServiceI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class MealRecordServiceImpl implements MealRecordServiceI {

    private final MealRecordRepository mealRecordRepository;
    private final ChildRepository childRepository;
    private final MealPlanRepository mealPlanRepository;
    private final MealRecordMapper mealRecordMapper;

    public MealRecordServiceImpl(MealRecordRepository mealRecordRepository,
                                 ChildRepository childRepository,
                                 MealPlanRepository mealPlanRepository,
                                 MealRecordMapper mealRecordMapper) {
        this.mealRecordRepository = mealRecordRepository;
        this.childRepository = childRepository;
        this.mealPlanRepository = mealPlanRepository;
        this.mealRecordMapper = mealRecordMapper;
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

    private static String optionalText(String value, int max, String label) {
        String text = value == null ? "" : value.trim();
        if (text.length() > max) {
            throw invalid(label + " cannot exceed " + max + " characters.");
        }
        return text;
    }

    private static LocalDate requiredDate(LocalDate value, String label) {
        if (value == null) throw invalid(label + " is required.");
        return value;
    }

    private static void notFuture(LocalDate value, String label) {
        if (value != null && value.isAfter(LocalDate.now())) {
            throw invalid(label + " cannot be in the future.");
        }
    }

    private static void notFuture(LocalDateTime value, String label) {
        if (value != null && value.isAfter(LocalDateTime.now())) {
            throw invalid(label + " cannot be in the future.");
        }
    }

    @Override
    @Transactional
    public MealRecordDto addMealRecord(MealRecordDto mealRecordDto) {
        MealRecordEntity entity = mealRecordMapper.toMealRecordEntity(mealRecordDto);
        entity.setId(null);
        entity.setChild(resolveChild(mealRecordDto));
        entity.setMealPlan(resolveMealPlan(mealRecordDto));
        validateMealRecord(entity.getMealDate(), entity.getMealType(), entity.getAteMeal(), entity.getNotes(), entity.getMealPlan());

        return mealRecordMapper.toMealRecordDto(mealRecordRepository.save(entity));
    }

    @Override
    public List<MealRecordDto> getAllMealRecords() {
        return mealRecordMapper.toMealRecordDtoList(mealRecordRepository.findAll());
    }

    @Override
    public Page<MealRecordDto> getMealRecordsPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return mealRecordRepository.findAll(pageable).map(mealRecordMapper::toMealRecordDto);
    }

    @Override
    public MealRecordDto getMealRecordById(long id) {
        MealRecordEntity entity = mealRecordRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Meal record not found", HttpStatus.NOT_FOUND
                ));

        return mealRecordMapper.toMealRecordDto(entity);
    }

    @Override
    @Transactional
    public MealRecordDto updateMealRecord(long id, MealRecordDto mealRecordDto) {
        MealRecordEntity existing = mealRecordRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Meal record not found", HttpStatus.NOT_FOUND
                ));

        existing.setMealDate(mealRecordDto.getMealDate());
        existing.setMealType(mealRecordDto.getMealType());
        existing.setAteMeal(mealRecordDto.getAteMeal());
        existing.setNotes(mealRecordDto.getNotes());
        existing.setChild(resolveChild(mealRecordDto));
        existing.setMealPlan(resolveMealPlan(mealRecordDto));
        validateMealRecord(existing.getMealDate(), existing.getMealType(), existing.getAteMeal(), existing.getNotes(), existing.getMealPlan());

        return mealRecordMapper.toMealRecordDto(
                mealRecordRepository.save(existing)
        );
    }

    @Override
    @Transactional
    public MealRecordDto deleteMealRecord(long id) {
        MealRecordEntity existing = mealRecordRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Meal record not found", HttpStatus.NOT_FOUND
                ));

        MealRecordDto dto = mealRecordMapper.toMealRecordDto(existing);
        mealRecordRepository.delete(existing);

        return dto;
    }

    private void validateMealRecord(java.time.LocalDate mealDate, String mealType,
                                    Boolean ateMeal, String notes, MealPlanEntity plan) {
        notFuture(requiredDate(mealDate, "Meal record date"), "Meal record date");
        String type = requiredText(mealType, 2, 30, "Meal type");
        if (!java.util.List.of("Breakfast", "Morning Snack", "Lunch", "Afternoon Snack", "Dinner", "Other").contains(type)) {
            throw new AppException("Select a valid meal type.", HttpStatus.BAD_REQUEST);
        }
        if (ateMeal == null) {
            throw new AppException("Select whether the child ate this meal.", HttpStatus.BAD_REQUEST);
        }
        optionalText(notes, 255, "Meal notes");
        if (plan == null || !mealDate.equals(plan.getMealDate()) || !type.equals(plan.getMealType())) {
            throw new AppException("The selected meal plan must match the recorded meal date and type.", HttpStatus.BAD_REQUEST);
        }
    }

    private ChildEntity resolveChild(MealRecordDto mealRecordDto) {
        if (mealRecordDto.getChild() == null
                || mealRecordDto.getChild().getId() == null) {
            throw new AppException(
                    "Child is required", HttpStatus.BAD_REQUEST
            );
        }

        return childRepository.findById(mealRecordDto.getChild().getId())
                .orElseThrow(() -> new AppException(
                        "Child not found", HttpStatus.BAD_REQUEST
                ));
    }

    private MealPlanEntity resolveMealPlan(MealRecordDto mealRecordDto) {
        if (mealRecordDto.getMealPlan() == null
                || mealRecordDto.getMealPlan().getId() == null) {
            throw new AppException(
                    "Meal plan is required", HttpStatus.BAD_REQUEST
            );
        }

        return mealPlanRepository.findById(mealRecordDto.getMealPlan().getId())
                .orElseThrow(() -> new AppException(
                        "Meal plan not found", HttpStatus.BAD_REQUEST
                ));
    }

}