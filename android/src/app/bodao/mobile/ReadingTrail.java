package app.bodao.mobile;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;

/** Transient navigation within one open thread. Persistent progress stays in Library. */
final class ReadingTrail {
  static final class Spot {
    final int floor, offset;
    final long no;
    final boolean po;

    Spot(int floor, long no, int offset, boolean po) {
      this.floor = floor;
      this.no = no;
      this.offset = offset;
      this.po = po;
    }
  }

  private final LinkedHashMap<Integer, Spot> pages = new LinkedHashMap<>();
  final ArrayDeque<Spot> quotes = new ArrayDeque<>();

  void savePage(int page, Spot spot) {
    int key = spot.po ? -page : page;
    pages.remove(key);
    pages.put(key, spot);
    if (pages.size() > 32) pages.remove(pages.keySet().iterator().next());
  }

  Spot page(int page, boolean po) {
    return pages.get(po ? -page : page);
  }

  void quote(Spot spot) {
    if (quotes.size() >= 16) quotes.removeLast();
    quotes.push(spot);
  }
}