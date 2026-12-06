
package reviewsystem.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reviewsystem.domain.model.strategy.RouletteWeightedSelectionStrategy;
import reviewsystem.domain.model.strategy.WeightedSelectionStrategy;
import reviewsystem.infrastructure.mybatis.*;
import reviewsystem.repository.KnowledgeRepository;
import reviewsystem.repository.QuestionRepository;
import reviewsystem.service.*;

import java.util.Random;

@Configuration(proxyBeanMethods = false)
public class ReviewConfiguration {
    @Bean
    KnowledgeRepository knowledgeRepository(ReviewMapper mapper) {
        return new MyBatisKnowledgeRepository(mapper);
    }

    @Bean
    QuestionRepository questionRepository(ReviewMapper mapper) {
        return new MyBatisQuestionRepository(mapper);
    }

    @Bean
    MyBatisWorkspaceStore workspaceStore(ReviewMapper mapper) {
        return new MyBatisWorkspaceStore(mapper);
    }

    @Bean
    KnowledgeService knowledgeService(KnowledgeRepository repository) {
        return new DefaultKnowledgeService(repository);
    }

    @Bean
    QuestionService questionService(QuestionRepository repository) {
        return new DefaultQuestionService(repository);
    }

    @Bean
    QuestionWeightCalculator questionWeightCalculator() {
        return new QuestionWeightCalculator();
    }

    @Bean
    WeightedSelectionStrategy weightedSelectionStrategy() {
        return new RouletteWeightedSelectionStrategy(new Random());
    }

    @Bean
    GradingService gradingService() {
        return new GradingService();
    }

    @Bean
    StatisticsService statisticsService() {
        return new StatisticsService();
    }
}
