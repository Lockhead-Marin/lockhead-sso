import { NavGroup } from "@patternfly/react-core";
import { useTranslation } from "react-i18next";
import { NavLink } from "react-router-dom";
import { useRealm } from "../context/realm-context/RealmContext";
import { lockheadSections, navGroups, toLockhead } from "./registry";
import { useLockheadAccess } from "./shared/useLockheadAccess";

/** Navigation groups Identity, Applications and Security; nothing without Lockhead access. */
export const LockheadNav = () => {
  const { t } = useTranslation();
  const { realm } = useRealm();
  const { enabled, hasRole } = useLockheadAccess();

  if (!enabled) {
    return null;
  }

  const visible = lockheadSections.filter((s) => hasRole(...s.roles));

  return navGroups(visible).map(({ group, sections }) => (
    <NavGroup
      key={group}
      aria-label={t(`lockhead.nav.${group}`)}
      title={t(`lockhead.nav.${group}`)}
      data-testid={`lockhead-nav-${group}`}
    >
      {sections.map(({ id, titleKey, navPath }) => (
        <li key={id}>
          <NavLink
            id={`nav-item-lockhead-${id}`}
            data-testid={`nav-item-lockhead-${id}`}
            to={toLockhead(realm, navPath ?? id)}
            className={({ isActive }) =>
              `pf-v5-c-nav__link${isActive ? " pf-m-current" : ""}`
            }
          >
            {t(titleKey)}
          </NavLink>
        </li>
      ))}
    </NavGroup>
  ));
};
