package com.example.service.configuration.controller_advice;

import com.example.service.configuration.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class ControllerExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleBusiness(BusinessException ex) {
        log.warn("Бизнес-ошибка: {}", ex.getMessage());
        return new ApiError(
                ex.getMessage(),
                HttpStatus.BAD_REQUEST.value(),
                LocalDateTime.now().toString()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));

        log.warn("Ошибка валидации входных параметров: {}", message);
        return new ApiError(
                message,
                HttpStatus.BAD_REQUEST.value(),
                LocalDateTime.now().toString()
        );
    }

    @ExceptionHandler(RedisConnectionFailureException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ApiError handleRedisConnection(RedisConnectionFailureException ex) {
        log.error("Критический сбой: Redis недоступен без возможности Fallback", ex);
        return new ApiError(
                "Сервис кэширования временно недоступен",
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                LocalDateTime.now().toString()
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleDataIntegrity(DataIntegrityViolationException ex) {
        log.error("Нарушение целостности данных в БД", ex);
        return new ApiError(
                "Конфликт сохранения данных (возможно, запись уже существует)",
                HttpStatus.CONFLICT.value(),
                LocalDateTime.now().toString()
        );
    }

    @ExceptionHandler(DataAccessException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ApiError handleDataAccess(DataAccessException ex) {
        log.error("Ошибка доступа к PostgreSQL или Redis", ex);
        return new ApiError(
                "Основное хранилище данных временно недоступно",
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                LocalDateTime.now().toString()
        );
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiError handleAllExceptions(Exception ex) {
        log.error("Непредвиденная системная ошибка", ex);
        return new ApiError(
                "Внутренняя ошибка сервера. Попробуйте позже.",
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                LocalDateTime.now().toString()
        );
    }
}
