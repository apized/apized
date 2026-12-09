package org.apized.micronaut.federation;

/** Internal, thread-confined marker for decoding trusted upstream responses. */
public final class RemoteResponseContext implements AutoCloseable {
  private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

  private RemoteResponseContext() {
    DEPTH.set(DEPTH.get() + 1);
  }

  public static RemoteResponseContext open() {
    return new RemoteResponseContext();
  }

  public static boolean isActive() {
    return DEPTH.get() > 0;
  }

  @Override
  public void close() {
    int depth = DEPTH.get() - 1;
    if (depth == 0) DEPTH.remove();
    else DEPTH.set(depth);
  }
}
