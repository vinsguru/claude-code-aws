---
description: Java Coding Standards for infra code
paths:
  - "src/**"
  - "environments/**"
  - "cdk.json"
---

# Java Coding Standards

## Null Handling

* Never return `null`.
* Use `Optional<T>` for return types where a value may be absent.
  * Never use `Optional` for parameters or fields.
* Return empty immutable collections instead of `null`.
* Let fields and variables hold `null` when a value is absent (e.g. an optional config key).
  * Wrap them with `Optional.ofNullable(...)` when returning them from a method.

```java
return Optional.empty();
return Collections.emptyList(); // or List.of()
return Collections.emptySet();  // or Set.of()
return Collections.emptyMap();  // or Map.of()
```

* Use `Objects.isNull()` and `Objects.nonNull()` for null checks. Never use `!= null` or `== null`.

```java
// Wrong
object != null
object == null

// Correct
Objects.nonNull(object)
Objects.isNull(object)
```

## Local Variables and Types

* Use `var` for every local variable whose type is obvious from its initializer.
* Give generic factory methods an explicit type parameter when assigned to `var`. Without it, the compiler infers `Object`.

```java
// Wrong: infers List<Object>
var list = Collections.emptyList();

// Correct: explicit type parameter
var list = Collections.<String>emptyList();
```

* Program to interfaces for fields, return types, and parameters. Use `var` for locals.

```java
// Wrong
private ArrayList<String> names;
public ArrayList<String> getNames() { ... }

// Correct
private List<String> names;
public List<String> getNames() { ... }
```

## Imports

* Import every class. Never write a fully qualified name in code.
* On a simple-name clash, import the class used most and qualify only the other.

## Records

* Use `record` types for every immutable data carrier. Never write a class with boilerplate getters for read-only data.
* Declare each field of a record with 2 or more fields on its own line, aligned to the opening parenthesis.

```java
// Wrong
record ItemSummary(Long id, String name, Double price, String category) {}

// Correct
record ItemSummary(Long id,
                   String name,
                   Double price,
                   String category) {
}
```

## Streams

* Prefer the Stream API over `for` and `while` loops for collection processing.
* Write stream chains one operation per line. Never chain operations on a single line.
* Extract complex lambda bodies into private methods or method references.

```java
// Wrong
var results = items.stream().filter(Item::isActive).toList();

// Correct
var results = items.stream()
        .filter(Item::isActive)
        .toList();
```

## Modern Java

* Use pattern matching for `instanceof` instead of casting.

```java
// Wrong
if (shape instanceof Circle) {
    Circle c = (Circle) shape;
    return c.radius();
}

// Correct
if (shape instanceof Circle c) {
    return c.radius();
}
```

* Use arrow (`->`) switch expressions instead of colon (`:`) switch statements.

```java
return switch (status) {
    case ENABLED -> "Enabled";
    case DISABLED -> "Disabled";
};
```

## String Building

* Use `String.format(...)` instead of `+` when building a string from more than one variable.

```java
// Wrong
var path = "/" + env + "/" + app + "/" + component + "/secrets/" + key + "-" + suffix;

// Correct
var path = String.format("/%s/%s/%s/secrets/%s-%s", env, app, component, key, suffix);
```
