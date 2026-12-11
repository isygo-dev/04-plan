package eu.isygoit.enums;

/**
 * Employment lifecycle states used by Workforce.
 */
public interface IEnumEmployeeStatus {

    int STR_ENUM_SIZE = 12;

    static StatusTone.Types tone(Types status) {
        if (status == null) {
            return StatusTone.Types.NEUTRAL;
        }
        return switch (status) {
            case ACTIVE -> StatusTone.Types.SUCCESS;
            case PROBATION -> StatusTone.Types.INFO;
            case ON_LEAVE, SUSPENDED -> StatusTone.Types.WARNING;
            case RESIGNED, TERMINATED, RETIRED, INACTIVE -> StatusTone.Types.NEUTRAL;
        };
    }

    enum Types implements IEnum {
        ACTIVE("ACTIVE"),
        PROBATION("PROBATION"),
        ON_LEAVE("ON_LEAVE"),
        SUSPENDED("SUSPENDED"),
        RESIGNED("RESIGNED"),
        TERMINATED("TERMINATED"),
        RETIRED("RETIRED"),
        INACTIVE("INACTIVE");

        private final String meaning;

        Types(String meaning) {
            this.meaning = meaning;
        }

        @Override
        public String meaning() {
            return meaning;
        }
    }
}
