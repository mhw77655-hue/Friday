package android.os;

/** Compile-only Android framework type stub. Never packaged in Friday's APK. */
public class Binder implements IBinder {
    public void attachInterface(IInterface owner, String descriptor) {}
    @Override public boolean transact(int code, Parcel data, Parcel reply, int flags) { return false; }
    @Override public String getInterfaceDescriptor() { return ""; }
    @Override public boolean pingBinder() { return true; }
    @Override public boolean isBinderAlive() { return true; }
    @Override public IInterface queryLocalInterface(String descriptor) { return null; }
    protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException { return false; }
}
