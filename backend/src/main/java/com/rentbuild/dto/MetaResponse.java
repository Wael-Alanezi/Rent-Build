package com.rentbuild.dto;

import java.util.List;

public record MetaResponse(List<Option> vehicleTypes, List<Option> cities) {

    public record Option(String value, String label) {
    }
}
