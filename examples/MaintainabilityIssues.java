public class MaintainabilityIssues {

    static final int maxStudents = 30;
    int StudentAge;

    public void CALCULATE_TOTAL() {
        System.out.println("Calculating");
    }

    public void registerStudent(String name, int age, String address, String phone, String email, String department) {
        System.out.println(name + age + address + phone + email + department);
    }

    public void printReportA(int[] scores) {
        int total = 0;
        for (int score : scores) {
            total += score;
        }
        double average = (double) total / scores.length;
        System.out.println("Total: " + total);
        System.out.println("Average: " + average);
    }

    public void printReportB(int[] scores) {
        int total = 0;
        for (int score : scores) {
            total += score;
        }
        double average = (double) total / scores.length;
        System.out.println("Total: " + total);
        System.out.println("Average: " + average);
    }

    public String classify(int score, boolean active, boolean verified) {
        if (active) {
            if (verified) {
                if (score > 50) {
                    if (score > 90) {
                        return "Excellent";
                    }
                    return "Good";
                }
            }
        }
        return "Unknown";
    }

    public int longMethod(int value) {
        int result = value;
        result = result + 1;
        result = result + 2;
        result = result + 3;
        result = result + 4;
        result = result + 5;
        result = result + 6;
        result = result + 7;
        result = result + 8;
        result = result + 9;
        result = result + 10;
        result = result + 11;
        result = result + 12;
        result = result + 13;
        result = result + 14;
        result = result + 15;
        result = result + 16;
        result = result + 17;
        result = result + 18;
        result = result + 19;
        result = result + 20;
        result = result + 21;
        result = result + 22;
        result = result + 23;
        result = result + 24;
        result = result + 25;
        result = result + 26;
        result = result + 27;
        result = result + 28;
        return result;
    }
}

class student_information {
    int StudentAge;
}
