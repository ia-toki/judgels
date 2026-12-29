import { HTMLTable } from '@blueprintjs/core';
import { Flex } from '@blueprintjs/labs';

import { UserRef } from '../../../../../components/UserRef/UserRef';

export function ContestContestantAddResultTable({ addedProfilesMap, alreadyAddedProfilesMap, unknownUsernames }) {
  const renderContestantsTable = (title, profilesMap) => {
    const usernames = Object.keys(profilesMap)
      .slice()
      .sort((u1, u2) => u1.localeCompare(u2));

    if (usernames.length === 0) {
      return null;
    }

    const rows = usernames.map(username => (
      <tr key={username}>
        <td>
          <UserRef profile={profilesMap[username]} />
        </td>
      </tr>
    ));

    return (
      <div>
        <h5>
          {title} ({usernames.length})
        </h5>
        <HTMLTable striped className="table-list-condensed">
          <tbody>{rows}</tbody>
        </HTMLTable>
      </div>
    );
  };

  const renderUsernamesTable = (title, usernames) => {
    if (usernames.length === 0) {
      return null;
    }

    const rows = usernames
      .slice()
      .sort((u1, u2) => u1.localeCompare(u2))
      .map(username => (
        <tr key={username}>
          <td>{username}</td>
        </tr>
      ));

    return (
      <div>
        <h5>
          {title} ({usernames.length})
        </h5>
        <HTMLTable striped className="table-list-condensed">
          <tbody>{rows}</tbody>
        </HTMLTable>
      </div>
    );
  };

  return (
    <Flex flexDirection="column" gap={6}>
      {renderContestantsTable('Added contestants', addedProfilesMap)}
      {renderContestantsTable('Already contestants', alreadyAddedProfilesMap)}
      {renderUsernamesTable('Users not found', unknownUsernames)}
    </Flex>
  );
}
