
package reviewsystem;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import reviewsystem.infrastructure.mybatis.ReviewMapper;

@SpringBootApplication
@MapperScan(basePackageClasses = ReviewMapper.class)
public class ReviewServer {
    public static void main(String[] args) {
        SpringApplication.run(ReviewServer.class, args);
    }
}
