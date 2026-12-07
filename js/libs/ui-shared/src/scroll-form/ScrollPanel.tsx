/* eslint-disable react/jsx-no-useless-fragment */
// See: https://github.com/i18next/react-i18next/issues/1543
import { HTMLProps } from "react";
import { FormTitle } from "./FormTitle";

type ScrollPanelProps = HTMLProps<HTMLFormElement> & {
  title: string;
  scrollId: string;
};

export const ScrollPanel = (props: ScrollPanelProps) => {
  const { title, children, scrollId, className, ...rest } = props;
  return (
    // Lockhead: card classes for the frosted scroll panel and merged margin style
    <section
      {...rest}
      className={`pf-v5-c-card lh-scroll-panel ${className || ""}`.trim()}
      style={{ marginTop: "var(--pf-v5-global--spacer--lg)", ...rest.style }}
    >
      <>
        <FormTitle id={scrollId} title={title} />
        {children}
      </>
    </section>
  );
};
