package jor.collect;

import jor.util.Helpers;

import java.util.Iterator;
import java.util.function.BiConsumer;

/**
 * @author Jor234
 * @since 2021/4/25 23:1
 */
public class LinkedMyHashMap<K, V> extends MyHashMap<K, V> {
    public static class LinkedEntry<K, V> extends MyHashMap.Entry<K, V> {
		public LinkedEntry<K, V> p, n;
	}

	LinkedEntry<K, V> head, tail;
	private boolean reversed, accessOrder;

	public LinkedMyHashMap() {this(16);}
	public LinkedMyHashMap(int size) {super(size);}
	public LinkedMyHashMap(LinkedMyHashMap<K, V> map) {putAll(map);}

	@Override
	public Iterator<AbstractEntry<K, V>> __iterator() {return Helpers.cast(new EntryItr());}
	public final class EntryItr extends AbstractIterator<Entry<K, V>> {
		private final boolean rev = reversed;
		private LinkedEntry<K, V> entry = rev ? tail : head;

		@Override
		protected boolean computeNext() {
			while (true) {
				if (entry == null) return false;

				LinkedEntry<K, V> prev = entry;
				entry = rev ? entry.p : entry.n;
				if (prev.value == IntMap.UNDEFINED) continue;

				result = prev;
				return true;
			}
		}

		@Override
		protected void remove(Entry<K, V> obj) {LinkedMyHashMap.this.remove(obj.k);}
	}

	public void clear() {
		super.clear();
		tail = head = null;
	}

	@Override
	public void forEach(BiConsumer<? super K, ? super V> action) {
		boolean rev = reversed;
		LinkedEntry<K, V> e = rev ? tail : head;

		while (e != null) {
			action.accept(e.k, e.value);
			e = rev ? e.p : e.n;
		}
	}

	@Override
	protected void onPut(AbstractEntry<K, V> entry, V newV) {
		LinkedEntry<K, V> myEntry = (LinkedEntry<K, V>) entry;
		if (myEntry.value != IntMap.UNDEFINED) return;
		insert(myEntry);
	}

	private void insert(LinkedEntry<K, V> myEntry) {
		if (head == null) head = myEntry;

		myEntry.p = tail;
		if (tail != null) tail.n = myEntry;
		tail = myEntry;
	}

	@Override
	protected void onGet(AbstractEntry<K, V> entry) {
		if (accessOrder && entry != head) {
			onDel(entry);
			insert((LinkedEntry<K, V>) entry);
		}
	}

	@Override
	protected void onDel(AbstractEntry<K, V> entry) {
		LinkedEntry<K, V> myEntry = (LinkedEntry<K, V>) entry;

		if (myEntry.n == null) tail = myEntry.p;
		else myEntry.n.p = myEntry.p;

		if (myEntry.p == null) head = myEntry.n;
		else myEntry.p.n = myEntry.n;

		myEntry.p = myEntry.n = null;
	}

	protected AbstractEntry<K, V> useEntry() {
		LinkedEntry<K, V> entry = new LinkedEntry<>();
		entry.k = Helpers.cast(IntMap.UNDEFINED);
		entry.value = Helpers.cast(IntMap.UNDEFINED);
		return entry;
	}
}