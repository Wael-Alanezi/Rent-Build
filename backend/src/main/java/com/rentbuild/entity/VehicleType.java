package com.rentbuild.entity;

public enum VehicleType {
    EXCAVATOR("Excavator"),
    BULLDOZER("Bulldozer"),
    WHEEL_LOADER("Wheel Loader"),
    BACKHOE_LOADER("Backhoe Loader"),
    MOBILE_CRANE("Mobile Crane"),
    DUMP_TRUCK("Dump Truck"),
    CONCRETE_MIXER("Concrete Mixer"),
    FORKLIFT("Forklift"),
    ROAD_ROLLER("Road Roller"),
    MOTOR_GRADER("Motor Grader");

    private final String label;

    VehicleType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
