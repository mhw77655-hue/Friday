package android.os;

/** Compile-only Android framework type stub. Never packaged in Friday's APK. */
public interface IBinder {
    int FIRST_CALL_TRANSACTION = 1;
    int LAST_CALL_TRANSACTION = 0x00ffffff;
    int INTERFACE_TRANSACTION = 0x5f4e5446;

    boolean transact(int code, Parcel data, Parcel reply, int flags) throws RemoteException;
    String getInterfaceDescriptor() throws RemoteException;
    boolean pingBinder();
    boolean isBinderAlive();
    IInterface queryLocalInterface(String descriptor);
}
