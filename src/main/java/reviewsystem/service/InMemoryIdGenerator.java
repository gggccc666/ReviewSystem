package reviewsystem.service;

public final class InMemoryIdGenerator implements IdGenerator {

    private long nextId;

    public InMemoryIdGenerator(long firstId) {
        if (firstId < 1 || firstId > (long) Integer.MAX_VALUE + 1) {
            throw new IllegalArgumentException("起始试卷 ID 超出范围");
        }
        this.nextId = firstId;
    }

    @Override
    public int nextPaperId() {
        if (nextId > Integer.MAX_VALUE) {
            throw new IllegalStateException("试卷 ID 已用尽");
        }

        int paperId = (int) nextId;
        nextId++;
        return paperId;
    }
}