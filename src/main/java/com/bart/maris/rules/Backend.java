package com.bart.maris.rules;

import java.util.Map;

/**
 * The one way a rule reaches MARIS: run a backend program with its records.
 *
 * <p>Records are keyed by the program's parameter name ({@code XDCONTROL}, {@code VHYT31B_CRIT}, ...). Their values use
 * the record's JSON field names ({@code yrdTrkgYrd}, {@code dataRow[i].carNo}): text as String, numbers as Number,
 * groups as Map and arrays as List. Values are stored the way the old screens stored them: text is cut or padded to the
 * field length and numbers keep their low-order digits.
 */
public interface Backend {
    /**
     * Runs a program and returns every record it hands back, rows included (empty rows are not dropped).
     *
     * @throws BackendException when the call itself fails (the old screens saw this as sysVar.errorCode not "00000000")
     */
    Map<String, Map<String, Object>> call(String program, Map<String, Map<String, Object>> records);
}
