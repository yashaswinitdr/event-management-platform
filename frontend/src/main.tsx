import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter, redirect } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { ErrorPage } from './components/ErrorPage'
import { Layout, logoutAction, sessionLoader } from './components/Layout'
import { salesLoader, SalesPage, usersLoader, UsersPage } from './pages/AdminPages'
import { buyAction, EventPage, eventLoader } from './pages/EventPage'
import { EventsPage, eventsLoader } from './pages/EventsPage'
import { guestLoader, loginAction, LoginPage } from './pages/LoginPage'
import { myEventLoader, MyEventPage, saveEventAction } from './pages/MyEventPage'
import { MyEventsPage, myEventsLoader } from './pages/MyEventsPage'
import { cancelAction, orderLoader, OrderPage } from './pages/OrderPage'
import { OrdersPage, ordersLoader } from './pages/OrdersPage'
import { registerAction, RegisterPage } from './pages/RegisterPage'
import './index.css'

/** A loader gets the data before a page is shown. An action handles a sent form, and then the loaders run again. */
const router = createBrowserRouter([
  {
    id: 'session',
    loader: sessionLoader,
    shouldRevalidate: () => true, // so the menu is always right, also after a login that expired
    element: <Layout />,
    HydrateFallback: () => <p className="p-8">Loading…</p>,
    children: [
      {
        errorElement: <ErrorPage />,
        children: [
          { path: '/', loader: eventsLoader, element: <EventsPage /> },
          { path: '/events/:id', loader: eventLoader, action: buyAction, element: <EventPage /> },
          { path: '/login', loader: guestLoader, action: loginAction, element: <LoginPage /> },
          { path: '/register', loader: guestLoader, action: registerAction, element: <RegisterPage /> },
          { path: '/logout', loader: () => redirect('/'), action: logoutAction },
          { path: '/orders', loader: ordersLoader, element: <OrdersPage /> },
          { path: '/orders/:id', loader: orderLoader, action: cancelAction, element: <OrderPage /> },
          { path: '/my-events', loader: myEventsLoader, element: <MyEventsPage /> },
          { path: '/my-events/new', loader: myEventLoader, action: saveEventAction, element: <MyEventPage /> },
          { path: '/my-events/:id', loader: myEventLoader, action: saveEventAction, element: <MyEventPage /> },
          { path: '/admin/sales', loader: salesLoader, element: <SalesPage /> },
          { path: '/admin/users', loader: usersLoader, element: <UsersPage /> },
          { path: '*', loader: () => { throw new Response(null, { status: 404 }) }, element: null },
        ],
      },
    ],
  },
])

createRoot(document.getElementById('root')!).render(<StrictMode><RouterProvider router={router} /></StrictMode>)
