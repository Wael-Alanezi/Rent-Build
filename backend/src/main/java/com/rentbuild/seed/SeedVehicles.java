package com.rentbuild.seed;

import java.math.BigDecimal;
import java.util.List;

import com.rentbuild.entity.City;
import com.rentbuild.entity.VehicleType;

public final class SeedVehicles {

    public record Item(int owner, VehicleType type, String model, City city, String area, int year, String capacity,
                       int price, int minDays, boolean available, String description) {

        public BigDecimal pricePerDay() {
            return BigDecimal.valueOf(price).setScale(2);
        }
    }

    public static final List<Item> ITEMS = List.of(
            new Item(1, VehicleType.EXCAVATOR, "Caterpillar 320 GC", City.RIYADH, "Al Malqa", 2021,
                    "20 t operating weight", 1450, 2, true,
                    "Reliable 20-tonne crawler excavator for foundations, trenching and site prep. Serviced every 250 hours, GP bucket included."),
            new Item(1, VehicleType.BULLDOZER, "Caterpillar D6", City.RIYADH, "Al Sulay", 2019,
                    "215 hp, semi-U blade", 1850, 3, true,
                    "Heavy dozer for land clearing and bulk earthmoving. Comes with rear ripper and an experienced operator on request."),
            new Item(1, VehicleType.WHEEL_LOADER, "Komatsu WA380-8", City.RIYADH, "2nd Industrial City", 2020,
                    "3.3 m³ bucket", 1100, 1, true,
                    "Versatile wheel loader for loading trucks, stockpiling sand and aggregate. Air-conditioned cab and reversing camera."),
            new Item(1, VehicleType.MOBILE_CRANE, "Liebherr LTM 1050-3.1", City.RIYADH, "Al Narjis", 2018,
                    "50 t lifting capacity", 3800, 1, true,
                    "All-terrain 50-tonne mobile crane with 38 m telescopic boom. Certified load charts and third-party inspection report."),
            new Item(1, VehicleType.DUMP_TRUCK, "Volvo FMX 440 Tipper", City.RIYADH, "Al Kharj Road", 2022,
                    "20 m³ body", 950, 1, true,
                    "6x4 tipper truck for hauling excavated soil, gravel and demolition debris. GPS tracked with a licensed driver available."),
            new Item(1, VehicleType.FORKLIFT, "Toyota 8FG25", City.RIYADH, "2nd Industrial City", 2023,
                    "2.5 t lift, 4.5 m mast", 320, 1, true,
                    "Nearly new LPG forklift for warehouses and material yards. Side shift and solid tyres for rough site surfaces."),
            new Item(1, VehicleType.ROAD_ROLLER, "Bomag BW 213 D-5", City.MAKKAH, "Al Awali", 2020,
                    "12.5 t single drum", 650, 2, true,
                    "Single-drum vibratory roller for soil and base course compaction on roads and large building plots."),
            new Item(2, VehicleType.EXCAVATOR, "Komatsu PC210LC-11", City.JEDDAH, "Al Khumrah", 2022,
                    "22 t operating weight", 1350, 2, true,
                    "Fuel-efficient long-carriage excavator with hydraulic breaker lines. Ideal for utility trenches and basement digs."),
            new Item(2, VehicleType.BACKHOE_LOADER, "JCB 3CX Sitemaster", City.JEDDAH, "Al Safa", 2021,
                    "1.0 m³ loader bucket", 680, 1, true,
                    "The classic all-rounder: dig, load and backfill with one machine. Four buckets and pallet forks included."),
            new Item(2, VehicleType.CONCRETE_MIXER, "Mercedes-Benz Actros 3336 Mixer", City.JEDDAH,
                    "Industrial Area Phase 3", 2020, "9 m³ drum", 880, 1, true,
                    "Transit mixer truck for ready-mix delivery to sites across Jeddah. Drum cleaned and inspected after every job."),
            new Item(2, VehicleType.MOTOR_GRADER, "Caterpillar 140 GC", City.MAKKAH, "Al Shoqiyah", 2019,
                    "3.7 m moldboard", 1400, 3, true,
                    "Motor grader for road building, fine grading and ditch cutting. Cross-slope control and rear ripper fitted."),
            new Item(2, VehicleType.MOBILE_CRANE, "Tadano GR-600EX", City.MADINAH, "Al Aziziyah", 2017,
                    "60 t rough terrain", 4200, 2, false,
                    "Rough-terrain crane for heavy lifts on unpaved sites. Currently in scheduled maintenance, back in service soon."),
            new Item(2, VehicleType.DUMP_TRUCK, "Mercedes-Benz Arocs 4145 Tipper", City.MADINAH, "Industrial Area",
                    2021, "18 m³ body", 900, 1, true,
                    "Heavy-duty tipper for aggregate and earth haulage. Reinforced body and full insurance coverage."),
            new Item(2, VehicleType.FORKLIFT, "Hyster H3.0FT", City.JEDDAH, "Al Bawadi", 2022,
                    "3.0 t lift", 350, 1, true,
                    "Diesel forklift with pneumatic tyres for outdoor yards. Fork extensions available for long loads."),
            new Item(3, VehicleType.BULLDOZER, "Komatsu D65EX-18", City.DAMMAM, "2nd Industrial City", 2020,
                    "Semi-U blade", 1750, 3, true,
                    "Powerful crawler dozer for large earthworks and desert site leveling. Low hours and full service history."),
            new Item(3, VehicleType.WHEEL_LOADER, "Volvo L120H", City.DAMMAM, "Al Faisaliyah", 2021,
                    "3.5 m³ bucket", 1050, 1, true,
                    "Smooth and efficient loader with load-weighing system. Great for batching plants and quarry work."),
            new Item(3, VehicleType.BACKHOE_LOADER, "Caterpillar 432", City.KHOBAR, "Al Thuqbah", 2020,
                    "Extendable stick", 650, 1, true,
                    "Backhoe loader with extendable stick for deeper digs. Perfect for villa projects and municipal works."),
            new Item(3, VehicleType.CONCRETE_MIXER, "Volvo FM 400 Mixer", City.KHOBAR, "Al Aqrabiyah", 2019,
                    "10 m³ drum", 850, 1, true,
                    "High-capacity mixer truck serving Khobar and Dammam. Experienced driver included in the daily rate."),
            new Item(3, VehicleType.ROAD_ROLLER, "Dynapac CA2500D", City.DAMMAM, "Al Shulah", 2022,
                    "10 t vibratory drum", 600, 2, true,
                    "Compact vibratory roller for asphalt patching, parking lots and sub-base layers."),
            new Item(3, VehicleType.MOTOR_GRADER, "Volvo G946", City.KHOBAR, "Industrial Area", 2018,
                    "4.3 m moldboard", 1350, 2, true,
                    "Wide-blade grader for highway shoulders and large plots. Automatic blade control for precise finishing."));

    private SeedVehicles() {
    }
}
