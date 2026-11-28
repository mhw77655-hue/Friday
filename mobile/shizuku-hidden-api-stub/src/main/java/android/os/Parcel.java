package android.os;

/** Compile-only Android framework type stub. Never packaged in Friday's APK. */
public class Parcel {
    public static Parcel obtain() { return new Parcel(); }
    public void recycle() {}
    public void writeInterfaceToken(String descriptor) {}
    public void enforceInterface(String descriptor) {}
    public void writeString(String value) {}
    public String readString() { return null; }
    public void writeNoException() {}
    public void readException() throws RemoteException {}
    public void writeInt(int value) {}
    public int readInt() { return 0; }
    public void writeLong(long value) {}
    public long readLong() { return 0L; }
    public void writeByteArray(byte[] value) {}
    public byte[] createByteArray() { return null; }
}
