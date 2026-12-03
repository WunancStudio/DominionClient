# DominionClient (Fabric client mod)

Client-only Fabric mod for Minecraft 26.3. It renders 3D territory borders sent by the
`DominionClient-Adapter` Paper plugin over the `dominionclient:main` plugin-message channel.

- Requires Java 25, Fabric Loader 0.20.1, Fabric API 0.168.0+26.3.
- Is declared `"environment": "client"` and is never loaded on a dedicated server.
- Configuration: `config/dominionclient.json` (created on first launch).
- Build: `./gradlew build` → `build/libs/dominionclient-1.0.0.jar`.
- Protocol and deployment notes: see the repository root `README.md`.

The mod does not depend on DominionAPI; it only consumes border bounds, dimension, color and animation
timings from the adapter.
