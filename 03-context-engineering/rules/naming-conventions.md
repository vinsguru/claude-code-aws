# Naming Conventions

* S3 bucket names start with `hotel-booking-`
* Lambda functions use verb-noun (e.g., `create-booking`, `cancel-booking`)
* DynamoDB tables use singular PascalCase (e.g., `Booking`, `Guest`)
* SQS queues end with `-queue` (e.g., `booking-queue`)
  * Dead-letter queues end with `-dlq` (e.g., `booking-dlq`)
* CloudWatch log groups use `/hotel-booking/<service>` (e.g., `/hotel-booking/payments`)
