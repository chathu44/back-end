package com.bit.backend.services;

import com.bit.backend.dtos.MealPlanDto;
import org.springframework.data.domain.Page;

import java.util.List;


public interface MealPlanServiceI {

    MealPlanDto addMealPlan(MealPlanDto mealPlanDto);

    List<MealPlanDto> getAllMealPlans();

    Page<MealPlanDto> getMealPlansPage(int page, int size);

    MealPlanDto getMealPlanById(long id);

    MealPlanDto updateMealPlan(long id, MealPlanDto mealPlanDto);

    MealPlanDto deleteMealPlan(long id);
}