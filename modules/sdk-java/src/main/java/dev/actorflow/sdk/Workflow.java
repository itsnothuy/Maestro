package dev.actorflow.sdk;

import java.time.Instant;

/** Minimal DSL: users implement a pure function; side-effects are handled elsewhere. */
public interface Workflow<M> {
  String workflowId();
  void onMessage(M message, Instant when);
}
