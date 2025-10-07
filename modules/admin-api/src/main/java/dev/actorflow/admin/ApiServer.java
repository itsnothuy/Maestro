package dev.actorflow.admin;

import io.javalin.Javalin;

public final class ApiServer {
  public static void main(String[] args) {
    var app = Javalin.create(conf -> conf.showJavalinBanner = false);
    app.get("/health", ctx -> ctx.result("ok"));
    app.get("/api/owners", ctx -> ctx.json("{}"));
    app.get("/api/workflows/:id/history", ctx -> ctx.json("{}"));
    app.start(Integer.parseInt(System.getenv().getOrDefault("PORT", "8080")));
  }
}
