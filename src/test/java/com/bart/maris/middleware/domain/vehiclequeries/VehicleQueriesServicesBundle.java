package com.bart.maris.middleware.domain.vehiclequeries;

import com.bart.maris.middleware.engine.ScreenBundle;
import com.bart.maris.middleware.engine.egl.Ast;

/** TEST ONLY: the vehicle queries services' former bundle reads; generate and check VehicleQueriesScreenData. */
public final class VehicleQueriesServicesBundle {
    private VehicleQueriesServicesBundle() {}

    /** VehicleQueriesConsistTrackingService: the text a function's first if searches for, e.g. CarWithSoftVer: "$" */
    public static String searchedText(ScreenBundle screens, String function, String pkg) {
        Ast.Function f = screens.function(function, pkg);
        if (f == null) throw new IllegalStateException("function " + function + " not found");
        for (Ast.Stmt st : f.body()) {
            if (st instanceof Ast.If i) {
                String x = firstText(i.cond());
                if (x != null) return x;
            }
        }
        throw new IllegalStateException(function + " searches for no text");
    }

    private static String firstText(Ast.Expr e) {
        return switch (e) {
            case Ast.Str s -> s.value();
            case Ast.Call c -> c.args().stream().map(VehicleQueriesServicesBundle::firstText).filter(java.util.Objects::nonNull).findFirst().orElse(null);
            case Ast.Binary b -> { String x = firstText(b.left()); yield x != null ? x : firstText(b.right()); }
            default -> null;
        };
    }
}
