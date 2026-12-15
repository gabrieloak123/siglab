package br.ufrn.dimap.books;

import br.ufrn.dimap.books.recommendation.BookCandidateSource;
import br.ufrn.dimap.books.recommendation.BookSocialRecommendation;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import br.ufrn.dimap.siglab.framework.profile.AccountProfile;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({UserProfileRegistry.class, AccountProfile.class})
public class BooksApplication {

    public static void main(String[] args) {
        SpringApplication.run(BooksApplication.class, args);
    }

    @Bean
    SocialRecommendation bookSocialRecommendation(BookCandidateSource.Queries queries) {
        return new BookSocialRecommendation(new BookCandidateSource(queries));
    }
}
