
package reviewsystem.web;

import reviewsystem.service.PracticeApplicationService.Preview;

import java.util.UUID;

final class SessionState {
    final String owner;
    UUID token;
    Preview preview;

    SessionState(String owner) {
        this.owner = owner;
    }
}
