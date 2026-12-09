package org.apized.micronaut.federation;

/** Thread-confined marker for serialization of an outgoing remote mutation. */
public final class RemoteRequestContext implements AutoCloseable {
  private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

  private RemoteRequestContext() {
    DEPTH.set(DEPTH.get() + 1);
  }

  public static RemoteRequestContext open() {
    return new RemoteRequestContext();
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
