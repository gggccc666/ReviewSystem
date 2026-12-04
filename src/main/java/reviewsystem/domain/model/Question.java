package reviewsystem.domain.model;

import java.util.Map;

public class Question {
    //directKnowledge代表这个question是否是直接知识点
    //active代表该题是否启用，若是false说明它停用了。对应题目的逻辑删除
    private final int id;
    private final int knowledgePointId;
    private final QuestionType type;
    private final String stem;
    private final String answer;
    private final String explanation;
    private final boolean directKnowledge;
    private final boolean active;
    private final double defaultScore;
    /*选择题的字母和选项对应，可选项*/
    private final Map<String,String> options;

    private Question(int id,int knowledgePointId,QuestionType type,
                     String stem,String answer,String explanation,
                     boolean directKnowledge,boolean active,double defaultScore,
                     Map<String,String> options){
        if(id<=0){
            throw new IllegalArgumentException("题目id非正");
        }
        else if(knowledgePointId<=0){
            throw new IllegalArgumentException("知识点id非法");
        }
        else if(type==null){
            throw new IllegalArgumentException("题型为空!");
        }
        else if(stem==null||stem.isBlank()){
            throw new IllegalArgumentException("题干为空");
        }
        else if(answer==null||answer.isBlank()){
            throw new IllegalArgumentException("答案为空");
        }
        else if(!Double.isFinite(defaultScore)||defaultScore<=0){
            throw new IllegalArgumentException("默认分值不合法");
        }
        this.id=id;
        this.knowledgePointId=knowledgePointId;
        this.type=type;
        this.stem=stem;
        this.answer=answer;
        this.explanation=explanation;
        this.directKnowledge=directKnowledge;
        this.active=active;
        this.defaultScore=defaultScore;
        if (type == QuestionType.CHOICE) {
            if (options == null || options.isEmpty()) {
                throw new IllegalArgumentException("选择题必须有选项");
            }
            if (!options.containsKey(answer)) {
                throw new IllegalArgumentException("选择题答案必须对应一个选项");
            }
            this.options = Map.copyOf(options);
        } else {
            this.options = Map.of();
        }
    }
    /*两种构造方法*/
    public static Question createChoice(int id,int knowledgePointId,
                                        String stem,String answer,String explanation,
                                        boolean directKnowledge,boolean active,double defaultScore,
                                        Map<String,String> options){
        return new Question(id,knowledgePointId,QuestionType.CHOICE,stem,answer,explanation,directKnowledge,active,defaultScore,options);

    }

    public static Question createWithoutChoice(int id,int knowledgePointId,QuestionType type,
                                                   String stem,String answer,String explanation,
                                                   boolean directKnowledge,boolean active,double defaultScore){
        if(type==QuestionType.CHOICE){
            throw new IllegalArgumentException("传入题型为选择题，非法");
        }
        return new Question(id,knowledgePointId,type,stem,answer,explanation,directKnowledge,active,defaultScore,Map.of());
    }
    /*创建一个新对象，只替换启用状态*/
    public Question withActive(boolean active) {
        return new Question(id, knowledgePointId, type, stem, answer, explanation,
                directKnowledge, active, defaultScore, options);
    }

    /*getter*/
    public Map<String,String> getOptions(){
        return this.options;
    }

    public String getAnswer(){
        return this.answer;
    }

    public int getId(){
        return this.id;
    }

    public QuestionType getType(){
        return this.type;
    }

    public String getStem(){
        return this.stem;
    }

    public String getExplanation(){
        return this.explanation;
    }

    public boolean getActive(){
        return this.active;
    }

    public boolean getDirectKnowledge(){
        return this.directKnowledge;
    }

    public int getKnowledgePointId(){
        return this.knowledgePointId;
    }
    public double getDefaultScore(){
        return this.defaultScore;
    }
    /*getter*/
}
