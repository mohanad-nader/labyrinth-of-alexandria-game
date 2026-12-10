# `GameRegistry`: Manual GoF Singleton vs. Spring Bean Scope

`GameRegistry` is implemented as a **manual GoF Singleton** with a `private` constructor and an eagerly initialised `private static final GameRegistry INSTANCE = new GameRegistry();` exposed through `GameRegistry.getInstance()`.

In `AppConfig`, Spring registers a `@Bean` factory method (`gameRegistry()`) that returns `GameRegistry.getInstance()`. Because of this, Spring manages the bean within its DI container and injects it into `GameFacade` and `MazeBootstrap`, while the **one-instance guarantee** comes from `GameRegistry` itself rather than relying on Spring's default singleton scope. Any direct Java caller outside Spring still receives the same shared instance.

Thread safety comes from two mechanisms: JVM class initialisation guarantees safe, lock-free publication of `INSTANCE` before any thread can invoke `getInstance()`, and both internal stores (`mazes` and `games`) are backed by `ConcurrentHashMap` for safe concurrent reads and updates across parallel game sessions.
