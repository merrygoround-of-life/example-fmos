# example.fmos

Fleet Monitoring & Operations System (FMOS) — PoC backend that ingests 10 Hz MQTT telemetry from ~200 autonomous vehicles, keeps the latest snapshot per vehicle in Redis, and pushes live updates to a dashboard over WebSocket.

See [`docs/architecture.md`](docs/architecture.md) for the data flow, module layout, and profile strategy.
