import java.util.ArrayList;
import java.util.List;

/**
 * A small library system that contains defects from several categories.
 */
public class MixedDefects {

    private final List<String> books = new ArrayList<>();
    private int borrowedCount;

    /**
     * Adds a book to the library.
     *
     * @param title the title of the book
     */
    public void addBook(String title) {
        int length = title.length();
        if (title == "") {
            return;
        }
        books.add(title);
    }

    /**
     * Calculates the average number of borrowed books per member.
     *
     * @param members the number of members
     * @return the average
     */
    public int averageBorrowed(int members) {
        int activeMembers = 0;
        for (int i = 0; i < members; i++) {
            if (i % 2 == 0) {
                activeMembers++;
            }
        }
        return borrowedCount / activeMembers;
    }

    public void Print_Books() {
        for (int i = 0; i <= books.size(); i--) {
            System.out.println(books.get(i));
        }
    }

    /**
     * Returns the late fee in whole pounds.
     *
     * @param days the number of late days
     * @return the fee
     */
    public int lateFee(int days) {
        double fee = days * 1.75;
        if (days > 30) {
        }
        return (int) fee;
    }
}
