package reviewsystem.infrastructure.json;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import reviewsystem.domain.model.KnowledgePoint;
import reviewsystem.infrastructure.json.KnowledgePointJsonReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class KnowledgePointJsonReader {
    private final ObjectMapper mapper=new ObjectMapper();

    private static class PointJsonReaderHelper{
        private static int readInt(JsonNode node,String field){
            JsonNode intValue=node.required(field);
            int value=intValue.intValue();
            if(!intValue.isIntegralNumber()||!intValue.canConvertToInt()){
                throw new IllegalArgumentException(field+"必须是有限的int整数");
            }
            return value;
        }
        private static String readString(JsonNode node,String field){
            JsonNode stringValue=node.required(field);
            String value=stringValue.textValue();
            if(!stringValue.isTextual()){
                throw new IllegalArgumentException(field+"必须是Json String类型");
            }
            return value;
        }
        private static double readDouble(JsonNode node,String field){
            JsonNode doubleValue=node.required(field);
            double value=doubleValue.doubleValue();
            if (!doubleValue.isNumber()) {
                throw new IllegalArgumentException(field + " 必须是数字");
            }
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException(field + " 必须是有限数值");
            }
            return value;
        }
    }

    private KnowledgePoint getKnowledgePoint(JsonNode node){
        int id=PointJsonReaderHelper.readInt(node,"id");
        String name=PointJsonReaderHelper.readString(node,"name");
        String subject=PointJsonReaderHelper.readString(node,"subject");
        String chapter=PointJsonReaderHelper.readString(node,"chapter");
        double globalWeight=PointJsonReaderHelper.readDouble(node,"globalWeight");

        return new KnowledgePoint(id,name,subject,chapter,globalWeight);

    }

    public List<KnowledgePoint> read(Path path)throws IOException {
        List<KnowledgePoint> points=new ArrayList<>();
        String json= Files.readString(path);
        JsonNode root=mapper.readTree(json);
        if(!root.isArray()){
            throw new IllegalArgumentException("知识点库应该是json数组");
        }
        Set<Integer> pointId=new HashSet<>();
        for(JsonNode point:root){
            KnowledgePoint knowledgePoint=getKnowledgePoint(point);
            if(!pointId.add(knowledgePoint.getId())){
                throw new IllegalArgumentException("知识点id重复");
            }
            points.add(knowledgePoint);
        }
        return points;
    }
}
