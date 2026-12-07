package com.bart.maris.middleware.domain.vehiclequeries;

import com.bart.maris.middleware.domain.common.ScreenData;

/**
 * The fixed texts a statement group passes to a program, e.g. call "printDnC"(VTAM-NAME, "CT", ...) -> CT. Java
 * constants ({@link VehicleQueriesScreenData}, generated from the old screens and checked by VehicleQueriesScreenDataTest).
 */
final class VehicleQueriesProgramArguments {
    private VehicleQueriesProgramArguments() {}

    /** the first text literal among the arguments of the function's call of {@code program} */
    static String text(String function, String pkg, String program) {
        return ScreenData.text(VehicleQueriesScreenData.DATA, "VehicleQueriesProgramArguments.text", function, pkg, program);
    }
}
