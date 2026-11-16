# Lab 2 - Annotation and Debugging Experiments

## Part 4 - Annotation Experiment

Each annotation was removed separately from the existing Course classes. The application was run and the annotation was restored after the experiment.

| Annotation removed | Location | Observed result |
| --- | --- | --- |
| `@RestController` | `CourseController.java` | The application started, but `/courses` returned **404 Not Found**. Spring no longer registered the class as a controller. |
| `@GetMapping("/{id}")` | `CourseController.getCourseById()` | `/courses/2` returned **404 Not Found**. `/courses` still returned both courses because its own `@GetMapping` remained in place. |
| `@Service` | `CourseService.java` | The application failed to start. The constructor of `CourseController` required a `CourseService` bean that could not be found. |
| `@Repository` | `CourseRepository.java` | The application failed to start. The constructor of `CourseService` required a `CourseRepository` bean that could not be found. |

The controller experiments were checked in the browser using the application running in IntelliJ. The missing Service and Repository beans were observed in the application startup logs. All four annotations have been restored, and the Java source files match their original versions.

## Part 5 - Debugging Exercise

A breakpoint was placed on line 14 of `CourseService.java`:

```text
return courseRepository.findById(id);
```

The application was started in IntelliJ Debug mode and the following URL was opened:

```text
http://localhost:8080/courses/2
```

Execution paused at the breakpoint. The debugger showed:

| Value inspected | Observation |
| --- | --- |
| `id` | `2` (`Long`) |
| `courseRepository` | An existing `CourseRepository` instance with an `ArrayList` containing two courses |
| `courseRepository.findById(id)` | A `Course` with `id = 2`, `name = "Database Systems"`, and `capacity = 25` |

The returned Course was inspected using Evaluate Expression. Execution was then continued with Resume Program (`F9`). The browser displayed:

```json
{"id":2,"name":"Database Systems","capacity":25}
```

The debugger pauses the application before the selected statement executes, allowing the current variables and objects to be inspected. Resuming lets the request finish and return its JSON response.

## Part 6 - Git Checkpoint

The application annotations are restored. This file records the observations without leaving the application in a broken state.

```bash
git status
git add .
git commit -m "Complete Lab 2 experiments"
git log
git push
```

The breakpoint is an IntelliJ workspace setting and is not included in Git because `.idea` is ignored. To repeat the debugging exercise, set the breakpoint on the return statement above.
