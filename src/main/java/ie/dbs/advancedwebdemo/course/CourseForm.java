package ie.dbs.advancedwebdemo.course;

import jakarta.validation.constraints.*;

public class CourseForm {

    @NotBlank(message = "Course name is required")
    @Size(min = 3, max = 100,
          message = "Course name must contain between 3 and 100 characters")
    private String name;

    @NotNull(message = "Capacity is required")
    @Min(value = 1, message = "Capacity must be at least 1")
    @Max(value = 500, message = "Capacity cannot exceed 500")
    private Integer capacity;

    @NotNull(message = "A trainer must be selected")
    private Long trainerId;

    public CourseForm() {
    }

    public CourseForm(String name, Integer capacity, Long trainerId) {
        this.name = name;
        this.capacity = capacity;
        this.trainerId = trainerId;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public Long getTrainerId() { return trainerId; }
    public void setTrainerId(Long trainerId) { this.trainerId = trainerId; }
}
