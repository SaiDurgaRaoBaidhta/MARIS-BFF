package com.bart.maris.middleware.domain.common;

import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.ProgramResult;
import com.bart.maris.middleware.legacy.codec.CodecException;
import com.bart.maris.middleware.legacy.layout.FieldLayout;
import com.bart.maris.middleware.legacy.layout.FieldType;
import com.bart.maris.middleware.legacy.layout.ServiceDefinition;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.BackendException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The rules' {@link Backend} over the EGL REST services (the legacy layer). Values are stored the way the old screens
 * stored them before a call: text cut to the field, numbers to their digits (high-order digits dropped, extra decimal
 * places cut, NUM unsigned, SMALLINT/INT wrapped). A call that fails, or comes back with an error code, is a
 * {@link BackendException}; a value that does not belong to the record is a programming error and is thrown as is.
 */
public final class LegacyBackend implements Backend {
    private final LegacyProgramService legacy;

    public LegacyBackend(LegacyProgramService legacy) {
        this.legacy = legacy;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Map<String, Object>> call(String program, Map<String, Map<String, Object>> records) {
        ServiceDefinition def = legacy.definition(program);
        Map<String, Object> inputs = new LinkedHashMap<>();
        for (ServiceDefinition.Param p : def.params()) {
            if (p.kind() != ServiceDefinition.ParamKind.RECORD) continue;
            Map<String, Object> v = records.get(p.name());
            if (v == null) continue;
            inputs.put(p.name(), fit(legacy.layout(p.record()).fields(), v, p.name()));
        }
        for (String k : records.keySet()) {
            if (def.params().stream().noneMatch(p -> p.name().equalsIgnoreCase(k))) throw new CodecException(k, "is not a parameter of " + program);
        }
        ProgramResult res;
        try {
            res = legacy.execute(def.function(), inputs, false);
        } catch (CodecException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new BackendException(program + " did not go through: " + e.getMessage(), e);
        }
        Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        res.records().forEach((k, v) -> { if (v instanceof Map<?, ?> m) out.put(k, (Map<String, Object>) m); });
        return out;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> fit(List<FieldLayout> fields, Map<String, Object> values, String path) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : values.entrySet()) {
            FieldLayout f = fields.stream().filter(x -> !x.filler() && (x.json().equals(e.getKey()) || x.name().equals(e.getKey()))).findFirst()
                    .orElseThrow(() -> new CodecException(path + "." + e.getKey(), "is not a field of this record"));
            Object v = e.getValue();
            if (v == null) continue;
            if (f.isArray()) {
                if (!(v instanceof List<?> l)) throw new CodecException(path + "." + e.getKey(), "must be a list");
                List<Object> items = new ArrayList<>();
                for (int i = 0; i < Math.min(l.size(), f.occurs()); i++) items.add(l.get(i) == null ? null : element(f, l.get(i), path + "." + e.getKey()));
                out.put(e.getKey(), items);
            } else {
                out.put(e.getKey(), element(f, v, path + "." + e.getKey()));
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Object element(FieldLayout f, Object v, String path) {
        if (f.isGroup() && v instanceof Map<?, ?> m) return fit(f.children(), (Map<String, Object>) m, path);
        if (v instanceof Map<?, ?> || v instanceof List<?>) throw new CodecException(path, "must be a single value");
        FieldType t = f.type();
        if (f.isGroup() || t == FieldType.CHAR || t == FieldType.MBCHAR || t == FieldType.GROUP) {
            String s = v instanceof BigDecimal bd ? plain(bd) : v instanceof Number n ? plain(new BigDecimal(n.toString())) : String.valueOf(v);
            return s.length() > f.bytes() ? s.substring(0, f.bytes()) : s;
        }
        if (t == FieldType.HEX) return v;
        BigDecimal n = number(v).setScale(f.decimals(), RoundingMode.DOWN);
        int digits = switch (t) {
            case SMALLINT -> 5;
            case INT -> 10;
            case BIGINT -> 19;
            case BIN -> f.length() <= 4 ? 5 : f.length() <= 9 ? 10 : 19;
            default -> f.length();
        };
        BigInteger unscaled = n.unscaledValue(), kept = unscaled.abs().mod(BigInteger.TEN.pow(digits));
        if (unscaled.signum() < 0 && !t.isZoned()) kept = kept.negate();
        if (t.isBinary()) {
            long x = kept.longValue();
            kept = BigInteger.valueOf(f.bytes() == 2 ? (short) x : f.bytes() == 4 ? (int) x : x);
        }
        return f.decimals() == 0 ? (Object) kept.longValue() : new BigDecimal(kept, f.decimals());
    }

    private static BigDecimal number(Object v) {
        if (v instanceof BigDecimal bd) return bd;
        if (v instanceof Number n) return new BigDecimal(n.toString());
        if (v instanceof Boolean b) return b ? BigDecimal.ONE : BigDecimal.ZERO;
        String s = String.valueOf(v).strip();
        if (s.isEmpty()) return BigDecimal.ZERO;
        try { return new BigDecimal(s.startsWith("+") ? s.substring(1) : s); } catch (NumberFormatException e) { return BigDecimal.ZERO; }
    }

    private static String plain(BigDecimal bd) {
        return bd.signum() == 0 && bd.scale() <= 0 ? "0" : bd.toPlainString();
    }
}
