<#macro emailLayout>
<#local brand = ((properties.lockheadBrandName)!'')?has_content?then(properties.lockheadBrandName, (realmName)!'Lockhead SSO')>
<#local primaryColor = ((properties.lockheadPrimaryColor)!'')?has_content?then(properties.lockheadPrimaryColor, '#0f4c81')>
<!DOCTYPE html>
<html lang="${(locale.language)!'vi'}" dir="${(ltr!true)?then('ltr','rtl')}">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>${(subject)!brand}</title>
</head>
<body style="margin:0;padding:16px;background-color:#f4f6f9;color:#111827;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;line-height:1.5;">
  <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="max-width:600px;margin:0 auto;background-color:#ffffff;border:1px solid #cbd5e1;border-top:4px solid ${primaryColor};border-radius:6px;">
    <tr>
      <td style="padding:20px 24px 12px 24px;border-bottom:1px solid #e2e8f0;font-size:18px;font-weight:700;color:#111827;">
        ${brand}
      </td>
    </tr>
    <tr>
      <td style="padding:24px;font-size:15px;color:#111827;">
        <#nested>
      </td>
    </tr>
    <tr>
      <td style="padding:16px 24px;border-top:1px solid #e2e8f0;background-color:#f8fafc;font-size:12px;color:#4b5563;">
        ${msg("lockheadEmailFooter", brand)}
      </td>
    </tr>
  </table>
</body>
</html>
</#macro>
