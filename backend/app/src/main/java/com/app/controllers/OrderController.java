package com.app.controllers;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

import java.math.BigDecimal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.context.MessageSource;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.springframework.validation.annotation.Validated;

import com.app.services.OrderService;
import com.common.enums.OrderStatus;
import com.common.enums.OrderType;
import com.common.models.PaginatedResponse;
import com.common.models.order.OrderAdminRequestModel;
import com.common.models.order.OrderCustomerRequestModel;
import com.common.models.order.OrderModel;
import com.common.models.wrapper.WrapperUpdateRequest;
import com.handle_exceptions.support.ResilienceFallbackUtils;
import com.common.models.Response;
import com.logging.services.LoggingService;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;

import com.logging.models.LogContext;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

import lombok.RequiredArgsConstructor;

@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/orders")
public class OrderController {
    private final OrderService orderService;
    private final MessageSource messageSource;
    private final LoggingService log;

    private LogContext getLogContext(String methodName, List<Integer> orderIds) {
        return LogContext.builder()
            .module("app")
            .className(this.getClass().getSimpleName())
            .methodName(methodName)
            .ids(orderIds)
            .build();
    }

    @GetMapping("/filters")
    @PreAuthorize("hasRole('CUSTOMER')")
    @RateLimiter(name = "order-controller-customer-read", fallbackMethod = "filtersForCustomerFallback")
    public ResponseEntity<Response<PaginatedResponse<OrderModel>>> filtersForCustomer(
        Locale locale,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer id,
        @RequestParam(required = false) String orderNumber,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer tableNumber,
        @RequestParam(required = false) OrderStatus orderStatus,
        @RequestParam(required = false) OrderType orderType,
        @RequestParam(required = false) BigDecimal subTotal,
        @RequestParam(required = false) BigDecimal tax,
        @RequestParam(required = false) BigDecimal totalAmount,
        @PageableDefault(size = 5, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        LogContext logContext = getLogContext("filtersForCustomer", Collections.emptyList());
        log.logInfo("is running, preparing to call service ...!", logContext);

        Page<OrderModel> orderPage = orderService.filtersForCustomer(
            id, orderNumber, tableNumber,
            orderStatus, orderType,
            subTotal, tax, totalAmount, pageable
        );
        PaginatedResponse<OrderModel> paginatedResponse = PaginatedResponse.of(orderPage);
        Response<PaginatedResponse<OrderModel>> response = new Response<>(
            200,
            messageSource.getMessage("response.message.filterAndGetOrdersSuccess", null, locale),
            "orderModel",
            null,
            paginatedResponse
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @GetMapping("/filters/admin")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CASHIER')")
    @RateLimiter(name = "order-controller-staff-read", fallbackMethod = "filtersForAdminFallback")
    public ResponseEntity<Response<PaginatedResponse<OrderModel>>> filtersForAdmin(
        Locale locale,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer id,
        @RequestParam(required = false) String orderNumber,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer tableNumber,
        @RequestParam(required = false) @Min(value = 1, message = "{validate.param.id.min}") Integer waiterId,
        @RequestParam(required = false) String customerName,
        @RequestParam(required = false) String customerPhone,
        @RequestParam(required = false) String customerEmail,
        @RequestParam(required = false) OrderStatus orderStatus,
        @RequestParam(required = false) OrderType orderType,
        @RequestParam(required = false) BigDecimal subTotal,
        @RequestParam(required = false) BigDecimal tax,
        @RequestParam(required = false) BigDecimal totalAmount,
        @PageableDefault(size = 5, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        LogContext logContext = getLogContext("filtersForAdmin", Collections.emptyList());
        log.logInfo("is running, preparing to call service ...!", logContext);

        Page<OrderModel> orderPage = orderService.filtersForAdmin(
            id, orderNumber, tableNumber, waiterId,
            customerName, customerPhone, customerEmail,
            orderStatus, orderType, subTotal, tax, totalAmount, pageable
        );
        PaginatedResponse<OrderModel> paginatedResponse = PaginatedResponse.of(orderPage);
        Response<PaginatedResponse<OrderModel>> response = new Response<>(
            200,
            messageSource.getMessage("response.message.filterAndGetOrdersSuccess", null, locale),
            "orderModel",
            null,
            paginatedResponse
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }
    
    @PostMapping("")
    @PreAuthorize("isAuthenticated()")
    @RateLimiter(name = "controller-public-write", fallbackMethod = "createFallback")
    public ResponseEntity<Response<OrderModel>> create(
        Locale locale,
        @RequestBody @Valid OrderCustomerRequestModel order
    ) {
        LogContext logContext = getLogContext("create", Collections.emptyList());
        log.logInfo("is running, preparing to call service ...!", logContext);

        OrderModel createdOrder = orderService.create(order);
        Response<OrderModel> response = new Response<>(
            201,
            messageSource.getMessage("response.message.createOrdersSuccess", null, locale),
            "orderModel",
            null,
            createdOrder
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @PatchMapping("/{orderId}")
    @PreAuthorize("hasAnyRole('CUSTOMER')")
    @RateLimiter(name = "order-controller-customer-write", fallbackMethod = "updateFallback")
    public ResponseEntity<Response<OrderModel>> update(
        Locale locale,
        @RequestBody @Valid OrderCustomerRequestModel request,
        @PathVariable @NotNull @Min(value = 1, message = "{validate.param.id.min}") Integer orderId
    ) {
        LogContext logContext = getLogContext("update", Collections.singletonList(orderId));
        log.logInfo("is running, preparing to call service ...!", logContext);

        OrderModel updatedOrder = orderService.updateForCustomer(request, orderId);
        Response<OrderModel> response = new Response<>(
            200,
            messageSource.getMessage("response.message.updateOrdersSuccess", null, locale),
            "orderModel",
            null,
            updatedOrder
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @PutMapping("/admin")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CASHIER')")
    @RateLimiter(name = "order-controller-staff-write", fallbackMethod = "updateByAdminFallback")
    public ResponseEntity<Response<List<OrderModel>>> updateByAdmin(
        Locale locale,
        @RequestBody @Valid WrapperUpdateRequest<OrderAdminRequestModel> request
    ) {
        LogContext logContext = getLogContext(
            "updateByAdmin", request != null ? request.getIds() : Collections.emptyList()
        );
        log.logInfo("is running, preparing to call service ...!", logContext);

        List<OrderModel> updatedOrders = orderService.updateByAdmin(request.getUpdates(), request.getIds());
        Response<List<OrderModel>> response = new Response<>(
            200,
            messageSource.getMessage("response.message.updateOrdersSuccess", null, locale),
            "orderModel",
            null,
            updatedOrders
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @PatchMapping("/submit/{orderId}")
    @PreAuthorize("isAuthenticated()")
    @RateLimiter(name = "controller-public-write", fallbackMethod = "submitFallback")
    public ResponseEntity<Response<OrderModel>> submit(
        Locale locale,
        @PathVariable @NotNull @Min(value = 1, message = "{validate.param.id.min}")
        Integer orderId
    ) {
        LogContext logContext = getLogContext("submit", Collections.singletonList(orderId));
        log.logInfo("is running, preparing to call service ...!", logContext);

        OrderModel submittedOrder = orderService.submit(orderId);
        Response<OrderModel> response = new Response<>(
            200,
            messageSource.getMessage("response.message.submitOrderSuccess", null, locale),
            "orderModel",
            null,
            submittedOrder
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    @PatchMapping("/cancel/{orderId}")
    @PreAuthorize("isAuthenticated()")
    @RateLimiter(name = "controller-public-write", fallbackMethod = "cancelFallback")
    public ResponseEntity<Response<OrderModel>> cancel(
        Locale locale,
        @PathVariable @NotNull @Min(value = 1, message = "{validate.param.id.min}")
        Integer orderId
    ) {
        LogContext logContext = getLogContext("cancel", Collections.singletonList(orderId));
        log.logInfo("is running, preparing to call service ...!", logContext);

        OrderModel cancelled = orderService.cancel(orderId);
        Response<OrderModel> response = new Response<>(
            200,
            messageSource.getMessage("response.message.cancelOrderSuccess", null, locale),
            "orderModel",
            null,
            cancelled
        );
        log.logInfo("completed, returning response ...!", logContext);
        return ResponseEntity.status(response.statusCode()).body(response);
    }

    // ======================================== Fallback Methods ========================================

    @SuppressWarnings("unused")
    private ResponseEntity<Response<PaginatedResponse<OrderModel>>> filtersForCustomerFallback(
        Locale locale, Integer id, String orderNumber, Integer tableNumber, 
        OrderStatus orderStatus, OrderType orderType, BigDecimal subTotal, 
        BigDecimal tax, BigDecimal totalAmount, Pageable pageable, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "filtersForCustomer");
        return null;
    }

    @SuppressWarnings("unused")
    private ResponseEntity<Response<PaginatedResponse<OrderModel>>> filtersForAdminFallback(
        Locale locale, Integer id, String orderNumber, Integer tableNumber, Integer waiterId, String customerName, String customerPhone, String customerEmail, OrderStatus orderStatus, OrderType orderType, BigDecimal subTotal, BigDecimal tax, BigDecimal totalAmount, Pageable pageable, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "filtersForAdmin");
        return null;
    }

    @SuppressWarnings("unused")
    private ResponseEntity<Response<OrderModel>> createFallback(
        Locale locale, OrderCustomerRequestModel order, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "create");
        return null;
    }
    
    @SuppressWarnings("unused")
    private ResponseEntity<Response<OrderModel>> updateFallback(
        Locale locale, OrderCustomerRequestModel request, Integer orderId, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "update");
        return null;
    }
    
    @SuppressWarnings("unused")
    private ResponseEntity<Response<List<OrderModel>>> updateByAdminFallback(
        Locale locale, WrapperUpdateRequest<OrderAdminRequestModel> request, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "updateByAdmin");
        return null;
    }

    @SuppressWarnings("unused")
    private ResponseEntity<Response<OrderModel>> submitFallback(
        Locale locale, Integer orderId, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "submit");
        return null;
    }
    
    @SuppressWarnings("unused")
    private ResponseEntity<Response<OrderModel>> cancelFallback(
        Locale locale, Integer orderId, Exception e
    ) {
        ResilienceFallbackUtils.propagateRateLimitFailure(e, "cancel");
        return null;
    }
    
}
