package spendingtracker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * A binary min-heap written from scratch. The "smallest" item according to the comparator
 * is always at the top.
 *
 * The heap is stored as a list in level order: the children of the item at index i are at
 * 2i+1 and 2i+2, and its parent is at (i-1)/2. Adding and removing the top both take O(log n);
 * looking at the top takes O(1).
 */
public class MinHeap<T> {
    final List<T> items = new ArrayList<>();
    final Comparator<? super T> comparator;

    public MinHeap(Comparator<? super T> comparator) {
        this.comparator = Objects.requireNonNull(comparator, "comparator");
    }

    public int size() {
        return items.size();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    /** Returns the smallest item without removing it. */
    public T peek() {
        if (items.isEmpty()) {
            throw new NoSuchElementException("The heap is empty.");
        }
        return items.get(0);
    }

    /** Adds an item: put it in the first open spot, then swap it up while it is smaller than its parent. */
    public void add(T item) {
        items.add(item);
        siftUp(items.size() - 1);
    }

    /** Removes and returns the smallest item: move the last item to the top, then swap it down. */
    public T poll() {
        T top = peek();
        T last = items.remove(items.size() - 1);
        if (!items.isEmpty()) {
            items.set(0, last);
            siftDown(0);
        }
        return top;
    }

    void siftUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            if (comparator.compare(items.get(index), items.get(parent)) >= 0) {
                break;                       // already no smaller than its parent
            }
            swap(index, parent);
            index = parent;
        }
    }

    void siftDown(int index) {
        int n = items.size();
        while (true) {
            int left = 2 * index + 1;
            int right = left + 1;
            int smallest = index;
            if (left < n && comparator.compare(items.get(left), items.get(smallest)) < 0) {
                smallest = left;
            }
            if (right < n && comparator.compare(items.get(right), items.get(smallest)) < 0) {
                smallest = right;
            }
            if (smallest == index) {
                break;                       // no child is smaller, so it is in place
            }
            swap(index, smallest);
            index = smallest;
        }
    }

    private void swap(int a, int b) {
        T temp = items.get(a);
        items.set(a, items.get(b));
        items.set(b, temp);
    }

    /** Checks the heap rule (no item is smaller than its parent). Used by the tests. */
    boolean isValidHeap() {
        for (int i = 1; i < items.size(); i++) {
            if (comparator.compare(items.get(i), items.get((i - 1) / 2)) < 0) {
                return false;
            }
        }
        return true;
    }
}
