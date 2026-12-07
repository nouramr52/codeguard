import java.util.ArrayList;
import java.util.List;

/**
 * Keeps track of student grades and calculates simple statistics.
 */
public class CleanCode {

    private static final int PASSING_GRADE = 60;

    private final List<Integer> grades = new ArrayList<>();

    /**
     * Adds a grade if it is within the valid range of 0 to 100.
     *
     * @param grade the grade to add
     * @return true if the grade was added
     */
    public boolean addGrade(int grade) {
        if (grade < 0 || grade > 100) {
            return false;
        }
        grades.add(grade);
        return true;
    }

    /**
     * Calculates the average of all grades.
     *
     * @return the average, or 0 when no grades were added
     */
    public double calculateAverage() {
        if (grades.isEmpty()) {
            return 0.0;
        }
        int total = 0;
        for (int grade : grades) {
            total += grade;
        }
        return (double) total / grades.size();
    }

    /**
     * Counts how many grades are passing grades.
     *
     * @return the number of passing grades
     */
    public int countPassing() {
        int passing = 0;
        for (int i = 0; i < grades.size(); i++) {
            if (grades.get(i) >= PASSING_GRADE) {
                passing++;
            }
        }
        return passing;
    }

    /**
     * Prints a short summary of the grades.
     *
     * @param args command-line arguments (not used)
     */
    public static void main(String[] args) {
        CleanCode tracker = new CleanCode();
        tracker.addGrade(75);
        tracker.addGrade(90);
        tracker.addGrade(55);
        System.out.println("Average: " + tracker.calculateAverage());
        System.out.println("Passing: " + tracker.countPassing());
    }
}
