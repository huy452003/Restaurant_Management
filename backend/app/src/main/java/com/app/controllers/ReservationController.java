package com.app.controllers;

import org.springframework.web.bind.annotation.RestController;

import com.app.services.ReservationService;
import com.common.enums.ReservationStatus;
import com.common.models.PaginatedResponse;
import com.common.models.Response;
import com.common.models.reservation.ReservationAdminRequestModel;
import com.common.models.reservation.ReservationAvailabilityModel;
import com.common.models.reservation.ReservationCustomerCreateModel;
import com.common.models.reservation.ReservationCustomerUpdateModel;
import com.common.models.reservation.ReservationModel;
import com.common.models.wrapper.WrapperUpdateRequest;
import com.handle_exceptions.support.ResilienceFallbackUtils;
import com.logging.models.LogContext;
import com.logging.services.LoggingService;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.springframework.context.MessageSource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.validation.annotation.Validated;

import lombok.RequiredArgsConstructor;

@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/reservations")
public class ReservationController {
    private final ReservationService reservationService;
    private final LoggingService log;
    private final MessageSource messageSource;

    private LogContext getLogContext(String methodName, List<Integer> reservationIds) {
        return LogContext.builder()
            .module("app")
            .className(this.getClass().getSimpleName())
            .methodName(methodName)
            .ids(reservationIds)
            .build();
    }

    @GetMapping("/filters")
    @PreAuthorize("hasRole('CUSTOMER')")
    @RateLimiter(name = "reservation-controller-customer-read", fallbackMethod = "filtersForCustomerFallback")
    public ResponseEntity<Response<PaginatedResponse<ReservationModel>>> filtersForCustomer(
        Locale locale,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer id,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer tableNumber,
        @RequestParam(required = false) @DateTimeFormat(pattern = "dd-MM-yyyy") LocalDate reservationDate,
        @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime reservationTime,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer numberOfGuests,
        @RequestParam(required = false) ReservationStatus reservationStatus,
        @PageableDefault(size = 5, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        LogContext logContext = getLogContext("filtersForCustomer", Collections.emptyList());
        log.logInfo("is running, preparing to call service ...!", logContext); 

        Page<ReservationModel> reservationPage = reservationService.filtersForCustomer(
            id, tableNumber, reservationDate, reservationTime, numberOfGuests, reservationStatus, pageable
        );
        PaginatedResponse<ReservationModel> paginatedResponse = PaginatedResponse.of(reservationPage);
        Response<PaginatedResponse<ReservationModel>> response = new Response<>(
            200,
            messageSource.getMessage("response.message.filterAndGetReservationsSuccess", null, locale),
            "reservationModel",
            null,
            paginatedResponse
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @GetMapping("/filters/admin")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CASHIER')")
    @RateLimiter(name = "reservation-controller-staff-read", fallbackMethod = "filtersForAdminFallback")
    public ResponseEntity<Response<PaginatedResponse<ReservationModel>>> filtersForAdmin(
        Locale locale,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer id,
        @RequestParam(required = false) String customerName,
        @RequestParam(required = false) String customerPhone,
        @RequestParam(required = false) String customerEmail,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer tableNumber,
        @RequestParam(required = false) @DateTimeFormat(pattern = "dd-MM-yyyy") LocalDate reservationDate,
        @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime reservationTime,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer numberOfGuests,
        @RequestParam(required = false) ReservationStatus reservationStatus,
        @PageableDefault(size = 5, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        LogContext logContext = getLogContext("filtersForAdmin", Collections.emptyList());
        log.logInfo("is running, preparing to call service ...!", logContext);

        Page<ReservationModel> reservationPage = reservationService.filtersForAdmin(
            id, customerName, customerPhone, customerEmail,
            tableNumber, reservationDate, reservationTime, numberOfGuests, reservationStatus, pageable
        );
        PaginatedResponse<ReservationModel> paginatedResponse = PaginatedResponse.of(reservationPage);
        Response<PaginatedResponse<ReservationModel>> response = new Response<>(
            200,
            messageSource.getMessage("response.message.filterAndGetReservationsByAdminSuccess", null, locale),
            "reservationModel",
            null,
            paginatedResponse
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @GetMapping("/availability")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CASHIER','CUSTOMER')")
    @RateLimiter(name = "reservation-controller-availability", fallbackMethod = "availabilityFallback")
    public ResponseEntity<Response<ReservationAvailabilityModel>> availability(
        Locale locale,
        @RequestParam @NotNull @Min(value = 1, message = "{validate.param.id.min}") Integer tableNumber,
        @RequestParam @NotNull @DateTimeFormat(pattern = "dd-MM-yyyy") LocalDate date
    ) {
        LogContext logContext = getLogContext("availability", Collections.emptyList());
        log.logInfo("is running, preparing to call service ...!", logContext);

        ReservationAvailabilityModel data = reservationService.getTimeSlotAvailability(tableNumber, date);
        Response<ReservationAvailabilityModel> response = new Response<>(
            200,
            messageSource.getMessage("response.message.getReservationAvailabilitySuccess", null, locale),
            "reservationAvailability",
            null,
            data
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @PostMapping("")
    @PreAuthorize("hasRole('CUSTOMER')")
    @RateLimiter(name = "reservation-controller-customer-write", fallbackMethod = "createFallback")
    public ResponseEntity<Response<List<ReservationModel>>> create(
        Locale locale,
        @RequestBody @Valid List<ReservationCustomerCreateModel> reservations
    ) {
        LogContext logContext = getLogContext("create", Collections.emptyList());
        log.logInfo("is running, preparing to call service ...!", logContext);

        List<ReservationModel> created = reservationService.create(reservations);
        Response<List<ReservationModel>> response = new Response<>(
            201,
            messageSource.getMessage("response.message.createReservationsSuccess", null, locale),
            "reservationModel",
            null,
            created
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @PatchMapping("{reservationId}")
    @PreAuthorize("hasAnyRole('CUSTOMER')")
    @RateLimiter(name = "reservation-controller-customer-write", fallbackMethod = "updateForCustomerFallback")
    public ResponseEntity<Response<ReservationModel>> updateForCustomer(
        Locale locale,
        @RequestBody @Valid ReservationCustomerUpdateModel request,
        @PathVariable @NotNull @Min(value = 1, message = "{validate.param.id.min}") Integer reservationId
    ) {
        LogContext logContext = getLogContext(
            "updateForCustomer",
            Collections.singletonList(reservationId)
        );
        log.logInfo("is running, preparing to call service ...!", logContext);

        ReservationModel updated = reservationService.updateForCustomer(request, reservationId);
        Response<ReservationModel> response = new Response<>(
            200,
            messageSource.getMessage("response.message.updateReservationsSuccess", null, locale),
            "reservationModel",
            null,
            updated
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @PutMapping("/admin")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CASHIER')")
    @RateLimiter(name = "reservation-controller-staff-write", fallbackMethod = "updateByAdminFallback")
    public ResponseEntity<Response<List<ReservationModel>>> updateByAdmin(
        Locale locale,
        @RequestBody @Valid WrapperUpdateRequest<ReservationAdminRequestModel> request
    ) {
        LogContext logContext = getLogContext(
            "updateByAdmin",
            request != null ? request.getIds() : Collections.emptyList()
        );
        log.logInfo("is running, preparing to call service ...!", logContext);

        List<ReservationModel> updated = reservationService.updateByAdmin(request.getUpdates(), request.getIds());
        Response<List<ReservationModel>> response = new Response<>(
            200,
            messageSource.getMessage("response.message.updateReservationsByAdminSuccess", null, locale),
            "reservationModel",
            null,
            updated
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @PatchMapping("/cancel/{reservationId}")
    @PreAuthorize("isAuthenticated()")
    @RateLimiter(name = "controller-public-write", fallbackMethod = "cancelFallback")
    public ResponseEntity<Response<ReservationModel>> cancel(
        Locale locale,
        @PathVariable @NotNull @Min(value = 1, message = "{validate.param.id.min}") Integer reservationId
    ) {
        LogContext logContext = getLogContext("cancel", Collections.singletonList(reservationId));
        log.logInfo("is running, preparing to call service ...!", logContext);

        ReservationModel cancelled = reservationService.cancel(reservationId);
        Response<ReservationModel> response = new Response<>(
            200,
            messageSource.getMessage("response.message.cancelReservationSuccess", null, locale),
            "reservationModel",
            null,
            cancelled
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    // ======================================== Fallback Methods ========================================

    @SuppressWarnings("unused")
    private ResponseEntity<Response<PaginatedResponse<ReservationModel>>> filtersForCustomerFallback(
        Locale locale, Integer id, Integer tableNumber, 
        LocalDate reservationDate, LocalTime reservationTime, Integer numberOfGuests, 
        ReservationStatus reservationStatus, Pageable pageable, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "filtersForCustomer");
        return null;
    }   

    @SuppressWarnings("unused")
    private ResponseEntity<Response<PaginatedResponse<ReservationModel>>> filtersForAdminFallback(
        Locale locale, Integer id, String customerName, 
        String customerPhone, String customerEmail, Integer tableNumber, 
        LocalDate reservationDate, LocalTime reservationTime, Integer numberOfGuests, 
        ReservationStatus reservationStatus, Pageable pageable, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "filtersForAdmin");
        return null;
    }

    @SuppressWarnings("unused")
    private ResponseEntity<Response<ReservationAvailabilityModel>> availabilityFallback(
        Locale locale, Integer tableNumber, LocalDate date, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "availability");
        return null;
    }

    @SuppressWarnings("unused")
    private ResponseEntity<Response<List<ReservationModel>>> createFallback(
        Locale locale, List<ReservationCustomerCreateModel> reservations, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "create");
        return null;
    }   

    @SuppressWarnings("unused")
    private ResponseEntity<Response<ReservationModel>> updateForCustomerFallback(
        Locale locale, ReservationCustomerUpdateModel request, Integer reservationId, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "updateForCustomer");
        return null;
    }   

    @SuppressWarnings("unused")
    private ResponseEntity<Response<List<ReservationModel>>> updateByAdminFallback(
        Locale locale, WrapperUpdateRequest<ReservationAdminRequestModel> request, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "updateByAdmin");
        return null;
    }   

    @SuppressWarnings("unused")
    private ResponseEntity<Response<ReservationModel>> cancelFallback(
        Locale locale, Integer reservationId, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "cancel");
        return null;
    }       

}
