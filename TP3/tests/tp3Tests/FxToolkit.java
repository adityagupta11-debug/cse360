package tp3Tests;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;

/*******
 * <p> Title: FxToolkit Class. </p>
 *
 * <p> Description: Starts JavaFX once per test run for every window test class.  JavaFX cannot
 * restart after Platform.exit(), so stopping it in one class broke any window test class that
 * ran after it.  The JUnit launcher ends the JVM, so the toolkit is never stopped here.</p>
 *
 * <p> Used by Tp3WindowTests and SearchTermWindowTest. </p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
final class FxToolkit {

	private static boolean started;

	private FxToolkit() {
	}

	/**
	 * Starts JavaFX unless it is already running.
	 *
	 * @throws Exception when the toolkit does not start within 15 seconds
	 */
	static synchronized void start() throws Exception {
		if (started) return;
		CompletableFuture<Void> ready = new CompletableFuture<>();
		try {
			Platform.startup(() -> {
				Platform.setImplicitExit(false);
				ready.complete(null);
			});
		} catch (IllegalStateException startedElsewhere) {
			Platform.setImplicitExit(false);
			ready.complete(null);
		}
		ready.get(15, TimeUnit.SECONDS);
		started = true;
	}
}
