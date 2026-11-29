package sigma.ui;

/** Combo-box entry: shows a label, carries a value (null value = the "All"/"None" choice). */
final class Item<T> {
    final T value; final String label;
    Item(T value, String label) { this.value = value; this.label = label; }
    @Override public String toString() { return label; }
}
