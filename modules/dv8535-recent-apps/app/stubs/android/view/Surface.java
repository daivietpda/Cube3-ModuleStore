package android.view;

public class Surface {
    /** Android 10. */
    public void attachAndQueueBuffer(android.graphics.GraphicBuffer buffer) {
        throw new RuntimeException();
    }

    /** Android 11. */
    public void attachAndQueueBufferWithColorSpace(android.hardware.HardwareBuffer buffer, android.graphics.ColorSpace space) {
        throw new RuntimeException();
    }
}
