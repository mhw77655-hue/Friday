package android.content.pm;

import android.os.Binder;
import android.os.IBinder;
import android.os.IInterface;

/**
 * Minimal compile-only view of the hidden framework IPackageManager interface.
 * The real implementation is supplied by Android's boot class path at runtime
 * inside the Shizuku UserService process. This stub must never be packaged.
 */
public interface IPackageManager extends IInterface {
    abstract class Stub extends Binder implements IPackageManager {
        public static IPackageManager asInterface(IBinder binder) {
            throw new UnsupportedOperationException("compile-only hidden API stub");
        }
    }
}
