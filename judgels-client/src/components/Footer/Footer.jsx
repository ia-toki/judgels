import { Flex } from '@blueprintjs/labs';
import HTMLReactParser from 'html-react-parser';

import { getAppFooter } from '../../modules/webConfig';

import './Footer.scss';

export function Footer() {
  const footer = getAppFooter();

  return (
    <div className="footer">
      <small>
        <Flex justifyContent="end" gap={2}>
          <div>
            Powered by <a href="https://github.com/kompetitif/judgels">Judgels</a>
          </div>
          {footer && (
            <>
              <div>&middot;</div>
              <div className="footer__custom">{HTMLReactParser(footer)}</div>
            </>
          )}
        </Flex>
      </small>
    </div>
  );
}
