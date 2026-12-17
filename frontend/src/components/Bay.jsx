export default function Bay() {
  return (
    <svg className="bay" viewBox="0 0 560 240" aria-hidden="true" preserveAspectRatio="xMaxYMax meet">
      <circle cx="382" cy="104" r="61" fill="#ffdf9c" />
      <path fill="#224660" d="M0 196Q149 155 185 133T288 113L365 153 478 118 560 82V240H0Z" />
      <path fill="#21665f" d="M250 171Q345 146 419 121T560 47V240H250Z" />
      <path fill="#208671" d="M320 160Q437 154 496 108L560 84V240H320Z" />
      <path fill="#0b354b" d="M0 214Q86 182 182 162T348 151L560 153V240H0Z" />
      <path fill="#112e46" d="M377 156Q472 142 560 110V174Z" />
      <g stroke="#47bda9" fill="none" strokeWidth="1.25" opacity=".76">
        {Array.from({ length: 14 }, (_, i) => (
          <path
            key={i}
            d={`M${170 - i * 17} ${169 + i * 6} Q${255 + i * 3} ${134 + i * 8} 560 ${168 + i * 6}`}
          />
        ))}
      </g>
      <path fill="#ffe2a5" d="M336 155h66l-49 3zm18 7h62l-50 3zm-21 9h52l-34 2zm25 8h35l-40 2z" />
      <g transform="translate(263 101)">
        <path fill="#f6faf2" d="M32 0 0 64h32z" />
        <path fill="#68deb8" d="M36 17v47h23z" />
        <path fill="#061c31" d="M-4 68h69l-10 10H6z" />
      </g>
      <path
        stroke="#8acbc4"
        strokeWidth="2"
        fill="none"
        d="M198 66q6-1 10 5 3-7 10-8m21-18q5 0 8 4 2-5 7-6m23 28q4-1 7 3 1-4 6-5"
      />
    </svg>
  )
}
