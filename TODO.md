# TODO #

* Github actions
  * Fix problem in git step
* Messaging reliability
  * Add an Inbox library for consumers to persist processed `eventId` values and deduplicate redeliveries atomically with projection updates
* Informational BD
  * Aggregated information of reservations and hotels and rooms
  * Store in MongoDB or PostgreSQL with aggregate in jsonb field
  * Consume from Kafka HotelSnapshot, RoomSnapshot and ReservationSnapshot
  * Add redis cache
    * Cache reservations
    * Cache hotels
    * Cache rooms
* Simple UI
  * Show reservations
* Performance test with k6
  * Github action
* Mutation tests
  * Pitest: DONE for bc-hotel domain (Hotel/Room aggregates), run with
    `mvn -Pmutation test`; threshold 60/86% test strength. Pending: add real
    unit tests for bc-reservation domain, then enable pitest there (currently
    skipped: pitest.skip=true)
* Grafana metrics:
  * Response time of each endpoint (histogram)
  * Number of requests of each endpoint (counter)
  * Number of errors (loki)
  * Number of reservations created (counter)
  * ...
* Documentation
  * BMPN format ??
  * PlantUML for sequence diagrams ??
* Kubernetes
  * Helm chart
  * Deploy in minikube
  * ArgoCD??
  * AWS/Azure/GCP ??
* Frontend with angular or react
  * Show reservations
  * Create reservations
  * Delete reservations
  * Update reservations

