package org.apized.micronaut.federation;

/** Thread-confined marker for serialization of an outgoing remote mutation. */
public final class RemoteRequestContext implements AutoCloseable {
  private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);
  private static final ThreadLocal<Boolean> UPDATE = ThreadLocal.withInitial(() -> false);
  private static final ThreadLocal<java.util.Set<org.apized.core.model.Model>> PATH = ThreadLocal.withInitial(() -> java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()));

  private final boolean previousUpdate;

  private RemoteRequestContext(boolean update) {
    previousUpdate = UPDATE.get();
    UPDATE.set(update);
    DEPTH.set(DEPTH.get() + 1);
  }

  public static RemoteRequestContext open() {
    return new RemoteRequestContext(false);
  }

  public static RemoteRequestContext openUpdate() {
    return new RemoteRequestContext(true);
  }

  public static boolean isUpdate() { return UPDATE.get(); }

  public static boolean enter(org.apized.core.model.Model model) { return PATH.get().add(model); }

  public static void leave(org.apized.core.model.Model model) { PATH.get().remove(model); }

  public static boolean isActive() {
    return DEPTH.get() > 0;
  }

  @Override
  public void close() {
    int depth = DEPTH.get() - 1;
    if (depth == 0) { DEPTH.remove(); UPDATE.remove(); PATH.remove(); }
    else { DEPTH.set(depth); UPDATE.set(previousUpdate); }
  }
}
