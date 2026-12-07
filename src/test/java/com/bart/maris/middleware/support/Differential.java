package com.bart.maris.middleware.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.client.LegacyServiceClient;
import com.bart.maris.middleware.legacy.codec.RecordCodec;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.middleware.legacy.layout.FieldLayout;
import com.bart.maris.middleware.legacy.layout.FieldType;
import com.bart.maris.middleware.legacy.layout.LegacyCatalog;
import com.bart.maris.middleware.legacy.layout.RecordLayout;
import com.bart.maris.middleware.legacy.layout.ServiceDefinition;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Old against new: the engine-run original of a service (kept in the tests as the oracle) and its Java rewrite run
 * against the SAME randomized backend, and every program call (with every record sent) and every answer must match.
 *
 * <p>Each program call is answered from the seed and the call's position, so two runs that make the same calls get the
 * same answers. Answers are random but shaped by the record layouts: return codes 0 / 4 / 100 / 8 and calls that do not
 * go through, row counts, and text drawn from the literals the old screen compares against, so the checks between the
 * calls take every way they can.
 */
public final class Differential {
    private static final ObjectMapper JSON = new ObjectMapper().configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
    private final LegacyCatalog catalog = TestCatalog.get();
    private final long seed;
    private final List<String> pool;
    /**
     * program -> fixed answers (record -> values) laid over the random ones, e.g. to make a lookup find something;
     * "PROGRAM#n" fixes the n-th call of the program only (laid over the "PROGRAM" answer)
     */
    private final Map<String, Map<String, Map<String, Object>>> fixed;
    public final List<String> sent = new ArrayList<>();
    private final Map<String, Integer> callsOf = new java.util.HashMap<>();
    public final Clock clock = Clock.fixed(Instant.parse("2026-11-14T10:15:30Z"), ZoneId.of("America/Los_Angeles"));
    private final LegacyServiceClient client = mock(LegacyServiceClient.class);

    private Differential(long seed, List<String> pool, Map<String, Map<String, Map<String, Object>>> fixed) {
        this.seed = seed;
        this.pool = pool;
        this.fixed = fixed;
        when(client.call(any(), any())).thenAnswer(inv -> {
            ServiceDefinition def = inv.getArgument(0);
            List<Object> args = new ArrayList<>(inv.getArgument(1));
            Map<String, Object> in = new LinkedHashMap<>();
            for (int i = 0; i < def.params().size(); i++) {
                ServiceDefinition.Param p = def.params().get(i);
                if (p.kind() == ServiceDefinition.ParamKind.RECORD) in.put(p.name(), RecordCodec.decode(catalog.record(p.record()), (byte[]) args.get(i), true));
                else if (p.kind() == ServiceDefinition.ParamKind.PRIMITIVE) in.put(p.name(), args.get(i));
            }
            int n = sent.size();
            sent.add(def.function() + " " + JSON.writeValueAsString(in));
            int nth = callsOf.merge(def.function(), 1, Integer::sum);
            Random r = new Random(seed * 1_000_003L + n * 7919L + def.function().hashCode());
            if (r.nextInt(25) == 0) return new LegacyServiceClient.Reply(args, "SVCFAIL");
            for (int i = 0; i < def.params().size(); i++) {
                ServiceDefinition.Param p = def.params().get(i);
                if (p.kind() != ServiceDefinition.ParamKind.RECORD) continue;
                RecordLayout l = catalog.record(p.record());
                Map<String, Object> v = p.name().equals("XDCONTROL") ? control(r) : fill(l.fields(), r, 0);
                Map<String, Object> over = fixed.getOrDefault(def.function(), Map.of()).get(p.name());
                if (over != null) v.putAll(over);
                Map<String, Object> nthOver = fixed.getOrDefault(def.function() + "#" + nth, Map.of()).get(p.name());
                if (nthOver != null) v.putAll(nthOver);
                args.set(i, RecordCodec.encode(l, v));
            }
            return new LegacyServiceClient.Reply(args, "00000000");
        });
    }

    /** the inline mock maker keeps every mock (and what it answered) until told otherwise: thousands of runs would fill the heap */
    private void release() {
        org.mockito.Mockito.framework().clearInlineMock(client);
    }

    /** the scripted service client itself (an engine-run oracle that runs whole screens calls it directly) */
    public LegacyServiceClient client() {
        return client;
    }

    public LegacyProgramService legacy() {
        return new LegacyProgramService(catalog, client);
    }

    public MessageResolver messages() {
        return new MessageResolver(catalog);
    }

    private Map<String, Object> control(Random r) {
        Map<String, Object> x = new LinkedHashMap<>();
        int k = r.nextInt(12);
        x.put("urc", k < 7 ? 0 : k < 9 ? 4 : k < 11 ? 100 : 8);
        x.put("urowcnt", r.nextInt(7));
        if (r.nextBoolean()) x.put("umsgcode", pick(r, 8));
        return x;
    }

    private Map<String, Object> fill(List<FieldLayout> fields, Random r, int depth) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (FieldLayout f : fields) {
            if (f.filler()) continue;
            if (f.isArray()) {
                int rows = r.nextInt(5) == 0 ? 0 : 1 + r.nextInt(Math.min(f.occurs(), 5));
                List<Object> items = new ArrayList<>();
                for (int i = 0; i < rows; i++) items.add(element(f, r, depth));
                out.put(f.json(), items);
            } else {
                out.put(f.json(), element(f, r, depth));
            }
        }
        return out;
    }

    private Object element(FieldLayout f, Random r, int depth) {
        if (f.isGroup()) return fill(f.children(), r, depth + 1);
        FieldType t = f.type();
        if (t == FieldType.CHAR || t == FieldType.MBCHAR || t == FieldType.GROUP) return r.nextInt(4) == 0 ? "" : pick(r, f.bytes());
        if (t == FieldType.HEX) return "";
        int digits = switch (t) { case SMALLINT -> 4; case INT -> 9; case BIGINT -> 18; case BIN -> Math.min(f.length(), 9); default -> f.length(); };
        long max = (long) Math.pow(10, Math.min(digits - f.decimals(), 6)) - 1;
        long v = r.nextInt(3) == 0 ? 0 : r.nextInt(2) == 0 ? r.nextInt(6) : (long) (r.nextDouble() * max);
        if (t.isBinary() && r.nextInt(8) == 0) v = -v;
        return f.decimals() > 0 ? BigDecimal.valueOf(v).add(BigDecimal.valueOf(r.nextInt(10), 1)).setScale(f.decimals()) : v;
    }

    private String pick(Random r, int len) {
        String s = pool.isEmpty() || r.nextInt(5) == 0 ? Integer.toString(r.nextInt(100)) : pool.get(r.nextInt(pool.size()));
        return s.length() > len ? s.substring(0, len) : s;
    }

    /** what one run did: every call with its records, then the answer or the error */
    public record Run(List<String> calls, String outcome) {}

    public static Run run(Differential d, Function<Differential, Object> action) {
        String outcome;
        try {
            outcome = JSON.writeValueAsString(action.apply(d));
        } catch (RuntimeException e) {
            outcome = e.getClass().getSimpleName() + ": " + e.getMessage();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return new Run(List.copyOf(d.sent), outcome);
    }

    /**
     * runs old and new against the same backend for each seed and returns the seeds where they differ, with the first
     * difference (empty when they always agree)
     */
    public static List<String> compare(int seeds, List<String> pool, Map<String, Map<String, Map<String, Object>>> fixed,
                                       Function<Differential, Object> oldSide, Function<Differential, Object> newSide) {
        List<Long> all = new ArrayList<>();
        for (long s = 1; s <= seeds; s++) all.add(s);
        return compare(all, pool, fixed, oldSide, newSide);
    }

    /** as {@link #compare(int, List, Map, Function, Function)}, for the given seeds only */
    public static List<String> compare(List<Long> seeds, List<String> pool, Map<String, Map<String, Map<String, Object>>> fixed,
                                       Function<Differential, Object> oldSide, Function<Differential, Object> newSide) {
        List<String> diffs = new ArrayList<>();
        for (long s : seeds) {
            Differential da = new Differential(s, pool, fixed), db = new Differential(s, pool, fixed);
            Run a, b;
            try {
                a = run(da, oldSide);
                b = run(db, newSide);
            } finally {
                da.release();
                db.release();
            }
            if (a.equals(b)) continue;
            int i = 0;
            while (i < Math.min(a.calls.size(), b.calls.size()) && a.calls.get(i).equals(b.calls.get(i))) i++;
            String why = i < Math.max(a.calls.size(), b.calls.size())
                    ? "call " + (i + 1) + ":\n  old " + (i < a.calls.size() ? a.calls.get(i) : "(none)") + "\n  new " + (i < b.calls.size() ? b.calls.get(i) : "(none)")
                    : "answer:\n  old " + a.outcome + "\n  new " + b.outcome;
            diffs.add("seed " + s + ", " + why);
            if (diffs.size() >= 5) break;
        }
        return diffs;
    }

    private static final Pattern LITERAL = Pattern.compile("\"([^\"\\n]{0,60})\"");

    /** the text literals of the old screens' EGL (the bundle's function files whose name starts with a prefix), plus extras */
    public static List<String> literals(String functionFile, String functionPrefix, String... extra) {
        Set<String> out = new LinkedHashSet<>(List.of(extra));
        try (InputStream in = Differential.class.getResourceAsStream("/egl-screens/functions/" + functionFile)) {
            if (in == null) throw new IllegalStateException("no " + functionFile);
            String src = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
            Matcher fn = Pattern.compile("(?msi)^function\\s+(" + Pattern.quote(functionPrefix) + "[A-Z0-9_\\-#@$]*)\\s*\\(.*?^end\\s*$").matcher(src);
            while (fn.find()) {
                Matcher m = LITERAL.matcher(fn.group());
                while (m.find()) if (!m.group(1).isBlank()) out.add(m.group(1).strip());
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return new ArrayList<>(out);
    }
}
