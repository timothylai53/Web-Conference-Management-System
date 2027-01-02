// Pages already moved to the Style A tokens (docs/superpowers/specs/2027-01-02-style-a-redesign-design.md).
// Their stylesheets may only use var(--...) colours, so the look stays in styles.css.
import globalCss from '../styles.css' with { loader: 'text' };
import appCss from './app.css' with { loader: 'text' };
import headerCss from './layout/header/header.component.css' with { loader: 'text' };
import footerCss from './layout/footer/footer.component.css' with { loader: 'text' };
import paperSubmissionCss from './paper-submission/paper-submission-material.css' with { loader: 'text' };
import registrationCss from './registration-payment/registration-payment.component.css' with { loader: 'text' };
import reviewShellCss from './review-execution/review-execution.css' with { loader: 'text' };
import reviewerDashboardCss from './review-execution/reviewer-dashboard/reviewer-dashboard.css' with { loader: 'text' };
import gradingCss from './review-execution/grading/grading.css' with { loader: 'text' };
import discussionCss from './review-execution/discussion/discussion.css' with { loader: 'text' };
import conferenceCss from './conference/conference.css' with { loader: 'text' };
import tracksCss from './tracks/tracks.css' with { loader: 'text' };
import reviewSetupCss from './review-setup/review-setup.component.css' with { loader: 'text' };
import scheduleCss from './scheduling-program/schedule-view/schedule-view.component.css' with { loader: 'text' };
import adminDashboardCss from './admin-dashboard/admin-dashboard.css' with { loader: 'text' };
import landingCss from './landing/landing.component.css' with { loader: 'text' };
import authCss from './auth/auth.css' with { loader: 'text' };
import reviewerRegistrationCss from './reviewer-registration/reviewer-registration.component.css' with { loader: 'text' };
import userProfileCss from './user-profile/user-profile.css' with { loader: 'text' };

const CONVERTED: { name: string; css: string }[] = [
  { name: 'app/app.css', css: appCss },
  { name: 'layout/header', css: headerCss },
  { name: 'layout/footer', css: footerCss },
  { name: 'paper-submission', css: paperSubmissionCss },
  { name: 'registration-payment', css: registrationCss },
  { name: 'review-execution', css: reviewShellCss },
  { name: 'reviewer-dashboard', css: reviewerDashboardCss },
  { name: 'grading', css: gradingCss },
  { name: 'discussion', css: discussionCss },
  { name: 'conference', css: conferenceCss },
  { name: 'tracks', css: tracksCss },
  { name: 'review-setup', css: reviewSetupCss },
  { name: 'scheduling', css: scheduleCss },
  { name: 'admin-dashboard', css: adminDashboardCss },
  { name: 'landing', css: landingCss },
  { name: 'auth', css: authCss },
  { name: 'reviewer-registration', css: reviewerRegistrationCss },
  { name: 'user-profile', css: userProfileCss },
];

const RAW = [
  /#[0-9a-f]{3,8}\b/i,
  /\b(rgb|rgba|hsl|hsla)\(/i,
  /\b(white|black|red|blue|green|gray|grey|navy|orange|yellow|purple|pink|silver)\b/i,
];

/** Each declaration value in `css` that spells out a colour instead of using a token. */
function rawColours(css: string): string[] {
  return css
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .split(/[{};]/)
    .filter(part => part.includes(':') && !part.trim().startsWith('@'))
    .map(part => part.slice(part.indexOf(':') + 1).trim())
    .filter(value => RAW.some(pattern => pattern.test(value.replace(/var\(--[\w-]+/g, 'var('))));
}

/** WCAG contrast ratio of two #rrggbb colours (4.5 is the minimum for normal text). */
function contrast(first: string, second: string): number {
  const luminance = (hex: string) => {
    const [r, g, b] = [1, 3, 5]
      .map(i => parseInt(hex.slice(i, i + 2), 16) / 255)
      .map(c => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4));
    return 0.2126 * r + 0.7152 * g + 0.0722 * b;
  };
  const [light, dark] = [luminance(first), luminance(second)].sort((x, y) => y - x);
  return (light + 0.05) / (dark + 0.05);
}

/** The #rrggbb value of a colour token in styles.css. */
function token(name: string): string {
  const match = globalCss.match(new RegExp(`--${name}:\\s*(#[0-9a-f]{6});`, 'i'));
  if (!match) throw new Error(`--${name} is not a #rrggbb colour in styles.css`);
  return match[1];
}

describe('rawColours', () => {
  it('finds hex, rgb/hsl and named colours', () => {
    expect(rawColours('a{color:#fff}')).toEqual(['#fff']);
    expect(rawColours('a{background:rgba(0,0,0,.1)}').length).toBe(1);
    expect(rawColours('a{border:1px solid white}').length).toBe(1);
  });

  it('allows tokens, keywords and commented-out colours', () => {
    expect(rawColours('a{white-space:nowrap;color:var(--color-ink);background:transparent;fill:currentColor}')).toEqual([]);
    expect(rawColours('/* #fff */ a{color:var(--x)}')).toEqual([]);
    expect(rawColours('a{background:var(--color-navy);border-color:var(--tone-warning-border)}')).toEqual([]);
  });
});

describe('converted pages use only tokens', () => {
  it.each(CONVERTED)('$name', ({ css }) => {
    expect(rawColours(css)).toEqual([]);
  });
});

describe('styles.css', () => {
  it('no longer defines the colour names from before Style A', () => {
    expect(globalCss).not.toMatch(/--(primary-navy|secondary-navy|accent-[a-z]+|text-light|text-muted|text-dark|border-color|card-bg|success-green|warning-yellow|error-red)\s*:/);
  });

  // Pages sit on the soft grey canvas, cards and tables on white; Lighthouse checks both
  it.each(['color-ink', 'color-ink-2', 'color-muted'])('%s text is readable on both page backgrounds', text => {
    for (const background of ['color-canvas', 'color-canvas-soft']) {
      expect(contrast(token(text), token(background)), `${text} on ${background}`).toBeGreaterThanOrEqual(4.5);
    }
  });

  it('measures contrast the way WCAG does', () => {
    expect(contrast('#000000', '#ffffff')).toBeCloseTo(21);
    expect(contrast('#ffffff', '#767676')).toBeCloseTo(4.54, 2);
  });
});
