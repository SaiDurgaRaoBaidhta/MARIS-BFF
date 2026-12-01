/**
 * MARIS business rules in plain Java, moved out of the old EGL screens.
 *
 * <p>Everything under {@code com.bart.maris.rules} uses only the JDK and this package: no Spring, no middleware classes,
 * no EGL screen bundle. A rule reaches MARIS only through {@link com.bart.maris.rules.Backend}, which runs one old
 * backend program with its records. Today the middleware implements that port over the EGL REST services; in phase 2
 * the same rules can move into the backend with a Backend that runs the programs (or their Java replacements) directly.
 * {@code RulesPortabilityTest} keeps it that way.
 *
 * <p>Each rule class is a faithful translation of the old screen's statement groups (named in its Javadoc), keeping the
 * old order of program calls, the records they send and the checks between them.
 */
package com.bart.maris.rules;
