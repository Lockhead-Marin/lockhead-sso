package org.keycloak.lockhead.lifecycle;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.keycloak.models.KeycloakSession;
import org.keycloak.models.ModelDuplicateException;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.userprofile.UserProfile;
import org.keycloak.userprofile.UserProfileContext;
import org.keycloak.userprofile.UserProfileProvider;
import org.keycloak.userprofile.ValidationException;

/**
 * Creates the user through the realm user profile in the admin context, so its validations
 * (email format, phone pattern, account type options) apply as in the admin console.
 */
public final class ProfileUserCreator implements LifecycleService.UserCreator {

    public static final ProfileUserCreator INSTANCE = new ProfileUserCreator();

    private ProfileUserCreator() {
    }

    @Override
    public UserModel create(KeycloakSession session, RealmModel realm, String username,
            Map<String, List<String>> attributes) {
        Map<String, List<String>> all = new HashMap<>(attributes);
        all.put(UserModel.USERNAME, List.of(username));
        UserProfile profile = session.getProvider(UserProfileProvider.class).create(UserProfileContext.USER_API, all);
        try {
            return profile.create();
        } catch (ValidationException e) {
            ValidationException.Error error = e.getErrors().get(0);
            throw LifecycleProblem.invalid(error.getAttribute(),
                    error.getAttribute() + ": " + error.getMessage());
        } catch (ModelDuplicateException e) {
            throw LifecycleProblem.duplicate(UserModel.USERNAME, e.getMessage());
        }
    }
}
