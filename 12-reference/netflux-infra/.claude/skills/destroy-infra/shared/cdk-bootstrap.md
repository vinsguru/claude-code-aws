# Shared: CDK Bootstrap Stack

Applies to: the `CDKToolkit` stack in the environment's account and region.

1. Find the bootstrap bucket and container asset repository in the stack's resources.
2. Empty the bootstrap bucket, including every object version and delete marker.
3. Delete every image in the container asset repository.
4. Delete the `CDKToolkit` stack.
5. Delete the bootstrap bucket. The stack retains it on deletion.
6. Delete any other resource the stack retained.
7. Confirm the stack, the bucket, and the repository are all gone.
