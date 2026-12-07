package com.bart.maris.middleware.domain.vehiclemaint;

import com.bart.maris.middleware.engine.ScreenBundle;
import com.fasterxml.jackson.databind.JsonNode;

/** TEST ONLY: the vehicle maintenance services' former bundle reads; generate and check VehicleMaintScreenData. */
public final class VehicleMaintServicesBundle {
    private VehicleMaintServicesBundle() {}

    /** VehicleMaintCarService: the camera list's widget (its selected row feeds VHVM02IW DATA_ROW) */
    public static String cameraWidget(ScreenBundle bundle, String screen) {
        for (var c : bundle.screen(screen).path("connections")) {
            var a = c.path("a");
            if (a.path(0).path("id").asText().startsWith("screen.") && a.path(2).path("id").asText().equals("VHVM02IW")
                    && a.path(3).asText().equals("DATA_ROW data")) return a.path(0).path("id").asText().substring(7);
        }
        throw new IllegalStateException(screen + " has no camera list");
    }

    /** VehicleMaintTrackingService: the sort option the screen selects when it opens (aboutToOpenWidget -> widget, constant) */
    public static String openingIndex(ScreenBundle bundle, String screen, String widget) {
        for (JsonNode c : bundle.screen(screen).path("connections")) {
            JsonNode a = c.path("a");
            if (a.path(1).asText().equals("aboutToOpenWidget") && a.path(2).path("id").asText().equals("screen." + widget)) {
                for (JsonNode p : a.path(4)) if (p.path("args").path(0).asText().equals("value")) return p.path("args").path(1).asText();
            }
        }
        throw new IllegalStateException(screen + " selects no sort order when it opens");
    }
}
