package com.rentbuild.controller;

import java.util.Arrays;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.rentbuild.dto.MetaResponse;
import com.rentbuild.dto.MetaResponse.Option;
import com.rentbuild.entity.City;
import com.rentbuild.entity.VehicleType;

@RestController
public class MetaController {

    @GetMapping("/api/meta")
    public MetaResponse meta() {
        return new MetaResponse(
                Arrays.stream(VehicleType.values()).map(t -> new Option(t.name(), t.getLabel())).toList(),
                Arrays.stream(City.values()).map(c -> new Option(c.name(), c.getLabel())).toList());
    }
}
