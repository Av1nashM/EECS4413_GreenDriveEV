package ca.yorku.greendriveev.checkout;

import ca.yorku.greendriveev.model.User;

/** Guest accounts are ordinary users with a reserved, non-deliverable email domain. */
public final class GuestAccounts {

    private GuestAccounts() {}

    public static final String DOMAIN = "@guest.greendrive.invalid";

    public static boolean isGuest(User u) {
        return u != null && u.getEmail() != null && u.getEmail().toLowerCase().endsWith(DOMAIN);
    }
}
