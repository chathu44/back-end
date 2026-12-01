package com.bit.backend.services.impl;


import com.bit.backend.dtos.MealPlanDto;
import com.bit.backend.entities.ClassroomEntity;
import com.bit.backend.entities.MealPlanEntity;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.MealPlanMapper;
import com.bit.backend.repositories.ClassroomRepository;
import com.bit.backend.repositories.MealPlanRepository;
import com.bit.backend.services.MealPlanServiceI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class MealPlanServiceImpl implements MealPlanServiceI {

    private final MealPlanRepository mealPlanRepository;
    private final ClassroomRepository classroomRepository;
    private final MealPlanMapper mealPlanMapper;

    public MealPlanServiceImpl(MealPlanRepository mealPlanRepository,
                               ClassroomRepository classroomRepository,
                               MealPlanMapper mealPlanMapper) {
        this.mealPlanRepository = mealPlanRepository;
        this.classroomRepository = classroomRepository;
        this.mealPlanMapper = mealPlanMapper;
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

    private static LocalDate requiredDate(LocalDate value, String label) {
        if (value == null) throw invalid(label + " is required.");
        return value;
    }

    @Override
    @Transactional
    public MealPlanDto addMealPlan(MealPlanDto mealPlanDto) {
        validateMealPlan(mealPlanDto);
        MealPlanEntity entity = mealPlanMapper.toMealPlanEntity(mealPlanDto);
        entity.setId(null);
        entity.setClassroom(resolveClassroom(mealPlanDto));

        return mealPlanMapper.toMealPlanDto(mealPlanRepository.save(entity));
    }

    @Override
    public List<MealPlanDto> getAllMealPlans() {
        return mealPlanMapper.toMealPlanDtoList(mealPlanRepository.findAll());
    }

    @Override
    public Page<MealPlanDto> getMealPlansPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return mealPlanRepository.findAll(pageable).map(mealPlanMapper::toMealPlanDto);
    }

    @Override
    public MealPlanDto getMealPlanById(long id) {
        MealPlanEntity entity = mealPlanRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Meal plan not found", HttpStatus.NOT_FOUND
                ));

        return mealPlanMapper.toMealPlanDto(entity);
    }

    @Override
    @Transactional
    public MealPlanDto updateMealPlan(long id, MealPlanDto mealPlanDto) {
        validateMealPlan(mealPlanDto);
        MealPlanEntity existing = mealPlanRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Meal plan not found", HttpStatus.NOT_FOUND
                ));

        existing.setMealDate(mealPlanDto.getMealDate());
        existing.setMealType(mealPlanDto.getMealType());
        existing.setMenuItems(mealPlanDto.getMenuItems());
        existing.setClassroom(resolveClassroom(mealPlanDto));

        return mealPlanMapper.toMealPlanDto(mealPlanRepository.save(existing));
    }

    @Override
    @Transactional
    public MealPlanDto deleteMealPlan(long id) {
        MealPlanEntity existing = mealPlanRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Meal plan not found", HttpStatus.NOT_FOUND
                ));

        MealPlanDto dto = mealPlanMapper.toMealPlanDto(existing);
        mealPlanRepository.delete(existing);

        return dto;
    }

    private void validateMealPlan(MealPlanDto dto) {
        requiredDate(dto.getMealDate(), "Meal plan date");
        String type = requiredText(dto.getMealType(), 2, 30, "Meal type");
        if (!List.of("Breakfast", "Morning Snack", "Lunch", "Afternoon Snack", "Dinner", "Other").contains(type)) {
            throw new AppException("Select a valid meal type.", HttpStatus.BAD_REQUEST);
        }
        dto.setMealType(type);
        dto.setMenuItems(requiredText(dto.getMenuItems(), 2, 255, "Menu items"));
    }

    private ClassroomEntity resolveClassroom(MealPlanDto mealPlanDto) {
        if (mealPlanDto.getClassroom() == null
                || mealPlanDto.getClassroom().getId() == null) {
            return null;
        }

        return classroomRepository.findById(mealPlanDto.getClassroom().getId())
                .orElseThrow(() -> new AppException(
                        "Classroom not found", HttpStatus.BAD_REQUEST
                ));
    }

}