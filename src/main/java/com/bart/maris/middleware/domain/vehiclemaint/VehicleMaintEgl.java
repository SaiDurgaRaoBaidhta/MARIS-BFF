package com.bart.maris.middleware.domain.vehiclemaint;

import com.bart.maris.middleware.domain.common.ScreenData;
import java.util.List;

/**
 * Field lists read from an old statement group's conditions (the module's own helper, next to EglTexts), as Java
 * constants ({@link VehicleMaintScreenData}, generated from the old screens and checked by VehicleMaintScreenDataTest).
 */
final class VehicleMaintEgl {
    private VehicleMaintEgl() {}

    /** the fields of a record the first if of a statement group tests, in order, e.g. VHVM02IS-PRE-ADD's required fields */
    static List<String> testedFields(String function, String pkg, String record) {
        return ScreenData.texts(VehicleMaintScreenData.DATA, "VehicleMaintEgl.testedFields", function, pkg, record);
    }

    /** the fields compared as {@code A.F != B.F} anywhere in a statement group, e.g. VHVM03I-PRE-UP's change check */
    static List<String> comparedFields(String function, String pkg, String a, String b) {
        return ScreenData.texts(VehicleMaintScreenData.DATA, "VehicleMaintEgl.comparedFields", function, pkg, a, b);
    }
}
