import { AccountRegistrationErrors, accountAPI } from '../api/account';
import { NotFoundError } from '../api/error';
import { SubmissionError } from '../form/submissionError';

function toSubmissionError(error) {
  if (error.type === AccountRegistrationErrors.UsernameAlreadyExists) {
    return new SubmissionError({ username: error.message });
  }
  if (error.type === AccountRegistrationErrors.EmailAlreadyExists) {
    return new SubmissionError({ email: error.message });
  }
  return error;
}

export const registerUserMutationOptions = () => ({
  mutationFn: async data => {
    try {
      await accountAPI.registerUser(data);
    } catch (error) {
      throw toSubmissionError(error);
    }
  },
});

export const activateUserMutationOptions = () => ({
  mutationFn: emailCode => accountAPI.activateUser(emailCode),
});

export const resendActivationEmailMutationOptions = email => ({
  mutationFn: () => accountAPI.resendActivationEmail(email),
});

export const registerGoogleUserMutationOptions = () => ({
  mutationFn: async data => {
    try {
      await accountAPI.registerGoogleUser(data);
    } catch (error) {
      throw toSubmissionError(error);
    }
  },
});

export const requestResetPasswordMutationOptions = () => ({
  mutationFn: async email => {
    try {
      await accountAPI.requestResetPassword(email);
    } catch (error) {
      if (error instanceof NotFoundError) {
        throw new Error('Email not found.');
      }
      throw error;
    }
  },
});

export const resetPasswordMutationOptions = () => ({
  mutationFn: ({ emailCode, newPassword }) => accountAPI.resetPassword({ emailCode, newPassword }),
});
