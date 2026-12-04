package reviewsystem.domain.model;

/**
 * 保存一个知识点的编号、分类和公共重要度。
 * 字段在构造时完成校验，创建后保持不变。
 * 用户个人的薄弱程度由后续的 UserKnowledge 模型保存。
 */
public final class KnowledgePoint{
    /** 知识点唯一编号，必须大于零。 */
    private final int id;
    /** 知识点名称。 */
    private final String name;
    /** 所属科目，查询时按字符串精确匹配。 */
    private final String subject;
    /** 所属章节。 */
    private final String chapter;
    /** 公共重要度，取值为 [0, 1] 内的有限数值。 */
    private final double globalWeight;

    /**
     * 创建一个通过字段校验的知识点。
     *
     * @param id 大于零的知识点编号
     * @param name 非 null 且非空白的名称
     * @param subject 非 null 且非空白的科目
     * @param chapter 非 null 且非空白的章节
     * @param globalWeight [0, 1] 内的有限重要度
     * @throws IllegalArgumentException 任意参数不满足上述约束时抛出
     */
    public KnowledgePoint(int id,String name,String subject,String chapter,double globalWeight){
        if(id<=0){
            throw new IllegalArgumentException("知识点id非正");
        }
        else if(name==null||name.isBlank()){
            throw new IllegalArgumentException("知识点的名字不能为空");
        }
        else if(subject==null||subject.isBlank()){
            throw new IllegalArgumentException("知识点的科目不能为空");
        }
        else if(chapter==null||chapter.isBlank()){
            throw new IllegalArgumentException("知识点的所属章节不能为空");
        }
        else if(!Double.isFinite(globalWeight)||globalWeight>1||globalWeight<0){
            throw new IllegalArgumentException("知识点重要程度必须是 [0,1] 范围内的有限数值");
        }
        this.id=id;
        this.name=name;
        this.subject=subject;
        this.chapter=chapter;
        this.globalWeight=globalWeight;
    }

    public int getId(){
        return this.id;
    }
    public String getName(){
        return this.name;
    }
    public String getSubject(){
        return this.subject;
    }
    public String getChapter(){
        return this.chapter;
    }
    public double getGlobalWeight(){
        return this.globalWeight;
    }

}