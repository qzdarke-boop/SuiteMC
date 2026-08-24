package com.rede.wins.paper.topboard;

public final class TopWinsView {
    public static final int PAGE_SIZE = 10;
    public static final int MAX_PAGES = 10;

    private int page;

    public int getPage() { return page; }

    public int nextPage() {
        page = (page + 1) % MAX_PAGES;
        return page;
    }

    public int rankStart() {
        return page * PAGE_SIZE + 1;
    }

    public int rankEnd() {
        return rankStart() + PAGE_SIZE - 1;
    }
}
