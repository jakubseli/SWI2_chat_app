import { Alert, Box, Button, TextField } from '@mui/material';
import axios from 'axios';
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom';
import { API_URL } from '../config';

const SIGNUP_TOKEN_URL = `${API_URL}/api/auth/register`;

const Signup = () => {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');

  const [validUsername, setValidUsername] = useState(true);
  const [validPassword, setValidPassword] = useState(true);

  const [signupButtonClicked, setSignupButtonClicked] = useState(false);

  const [responseMsg, setResponseMsg] = useState('');
  const [signupOk, setSignupOk] = useState(false);

  useEffect(() => {
    setValidUsername(username.length > 0);
    setValidPassword(password.length > 0);
  }, [username, password]);

  function signup(e: any) {
    e.preventDefault();
    setSignupButtonClicked(true);
    if (!validUsername || !validPassword) {
      return;
    }

    const signupBody = {
      username: username,
      password: password
    };
    
    axios.post(SIGNUP_TOKEN_URL, signupBody)
      .then(response => {
        setSignupOk(true);
        setResponseMsg(response.data);
      })
      .catch(error => {
        setSignupOk(false);
        // the server says what is wrong (name taken, too long...); no response means it is down
        setResponseMsg(error.response?.data || "Cannot access registration server!");
      });

    setSignupButtonClicked(false);
  }

  return (
    <div>
      <h2>Please Sign up</h2>
      <form onSubmit={signup}>
        <Box>
          <TextField label='Username' onChange={e => setUsername(e.target.value)} />
        </Box>

        {!validUsername && signupButtonClicked ? (
          <Alert variant='standard' severity='error'>Required</Alert>
        ) : (
          <></>
        )}

        <Box>
          <TextField label='Password' type='password' onChange={e => setPassword(e.target.value)} />
        </Box>

        {!validPassword && signupButtonClicked ? (
          <Alert variant='standard' severity='error'>Required</Alert>
        ) : (
          <></>
        )}

        {responseMsg ? (
          <Alert variant='standard' severity={signupOk ? 'success' : 'error'}>{responseMsg}</Alert>
        ) : (
          <></>
        )}

        <Box>
          <Button
            type='submit'
            variant='contained'
          >
            Sign up
          </Button>
        </Box>
      </form>
      <h3>OR</h3>
      <Link to='/'>
        <Button>
          Log in
        </Button>
      </Link>
    </div>
  )
}

export default Signup