import {
  InputGroup,
  SearchInput,
  Toolbar,
  ToolbarContent,
  ToolbarItem,
} from "@patternfly/react-core";
import { KeyboardEvent, PropsWithChildren, ReactNode, useState } from "react";
import { useTranslation } from "react-i18next";

type TableToolbarProps = {
  toolbarItem?: ReactNode;
  subToolbar?: ReactNode;
  toolbarItemFooter?: ReactNode;
  searchTypeComponent?: ReactNode;
  inputGroupName?: string;
  inputGroupPlaceholder?: string;
  inputGroupOnEnter?: (value: string) => void;
};

export const TableToolbar = ({
  toolbarItem,
  subToolbar,
  toolbarItemFooter,
  children,
  searchTypeComponent,
  inputGroupName,
  inputGroupPlaceholder,
  inputGroupOnEnter,
}: PropsWithChildren<TableToolbarProps>) => {
  const { t } = useTranslation();
  const [searchValue, setSearchValue] = useState<string>("");

  const onSearch = (searchValue: string) => {
    setSearchValue(searchValue.trim());
    inputGroupOnEnter?.(searchValue.trim());
  };

  const handleKeyDown = (e: KeyboardEvent<HTMLInputElement>) => {
    if (e.key === "Enter") {
      onSearch(searchValue);
    }
  };

  // Lockhead: Liquid Glass table card wraps toolbar, body and footer; divider dropped
  return (
    <div className="pf-v5-c-card lh-table-card">
      <Toolbar data-testid="table-toolbar" className="lh-table-card__toolbar">
        <ToolbarContent>
          {inputGroupName && (
            <ToolbarItem className="lh-table-card__search-item">
              <InputGroup
                data-testid={inputGroupName}
                className="lh-search-input-group"
              >
                {searchTypeComponent}
                {inputGroupPlaceholder && (
                  <SearchInput
                    data-testid="table-search-input"
                    className="lh-search-pill"
                    placeholder={inputGroupPlaceholder}
                    aria-label={t("search")}
                    value={searchValue}
                    onChange={(_, value) => {
                      setSearchValue(value);
                    }}
                    onSearch={() => onSearch(searchValue)}
                    onKeyDown={handleKeyDown}
                    onClear={() => onSearch("")}
                  />
                )}
              </InputGroup>
            </ToolbarItem>
          )}
          {toolbarItem}
        </ToolbarContent>
      </Toolbar>
      {subToolbar && (
        <Toolbar className="lh-table-card__subtoolbar">
          <ToolbarContent>{subToolbar}</ToolbarContent>
        </Toolbar>
      )}
      <div className="lh-table-card__body">{children}</div>
      {toolbarItemFooter && (
        <Toolbar className="lh-table-card__footer">
          <ToolbarContent>{toolbarItemFooter}</ToolbarContent>
        </Toolbar>
      )}
    </div>
  );
};
