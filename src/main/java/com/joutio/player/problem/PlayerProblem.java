package com.joutio.player.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'un joueur et de son profil. */
public abstract sealed class PlayerProblem extends Problem {

    private PlayerProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class PlayerNotFound extends PlayerProblem {

        public PlayerNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:player:notFound", "No such player");
        }
    }

    /** Le compte existe, son profil n'est pas encore écrit. */
    public static final class ProfileNotFound extends PlayerProblem {

        public ProfileNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:profile:notFound", "No profile exists for this player");
        }
    }

    /** L'un des deux a bloqué l'autre ; le refus ne dit pas lequel. */
    public static final class PlayerUnavailable extends PlayerProblem {

        public PlayerUnavailable() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:player:unavailable", "This action is not available with this player");
        }
    }

    public static final class PseudonymTaken extends PlayerProblem {

        public PseudonymTaken() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:pseudonymTaken", "This pseudonym is already used by another player");
        }
    }

    public static final class InvalidPseudonym extends PlayerProblem {

        public InvalidPseudonym() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:pseudonymInvalid", "The pseudonym must be 3 to 20 characters: letters, digits or underscore, starting with a letter");
        }
    }

    public static final class BioEmpty extends PlayerProblem {

        public BioEmpty() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:bioEmpty", "An empty bio is removed, not kept");
        }
    }

    public static final class BioTooLong extends PlayerProblem {

        public BioTooLong() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:bioTooLong", "The bio must not exceed 300 characters");
        }
    }

    public static final class InvalidCountry extends PlayerProblem {

        public InvalidCountry() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:invalidCountry", "The country must be an ISO 3166-1 alpha-2 code");
        }
    }

    public static final class BannerEmpty extends PlayerProblem {

        public BannerEmpty() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:bannerUrlEmpty", "An empty banner is removed, not kept");
        }
    }

    public static final class BannerTooLong extends PlayerProblem {

        public BannerTooLong() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:bannerUrlTooLong", "The banner URL must not exceed 1024 characters");
        }
    }
}
