package com.aziz.product.controller;

import com.aziz.product.dto.request.StockChange;
import com.aziz.product.dto.response.VariantInfo;
import com.aziz.product.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Validated
@RestController
@RequestMapping("/internal/variants")
@RequiredArgsConstructor
public class InternalVariantController {
    private final InventoryService service;

    @GetMapping
    public List<VariantInfo> find(@RequestParam List<Long> ids) {
        return service.find(ids);
    }

    @PostMapping("/reserve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reserve(@RequestBody List<@Valid StockChange> changes) {
        service.reserve(changes);
    }

    @PostMapping("/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@RequestBody List<@Valid StockChange> changes) {
        service.release(changes);
    }
}